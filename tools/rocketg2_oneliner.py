#!/usr/bin/env python3
"""Rocket Prep Group 2 (flavor rocketg2): every MCQ of books 1-5 rewritten as one-liners, ONE PER FACT, with the
OpenAI API, in the style of the "APPSC Rocket One-liners" app (tools/rocket_oneliner.py): a short one-line question,
4 short options of one kind, one fact each, e.g.
    {"s": "What was India's IMR in 1951?", "o": ["47", "39", "146", "80"], "a": 2, "x": "IMR 1951 → 2010 → 2014 – 146 → 47 → 39 ..."}

Current Affairs is NOT converted (it is already one-liners): every MCQ of book 6 and any MCQ of books 1-5 whose topic
sits in a Current Affairs (P4) unit or is filed under a P4 leaf stays exactly as it is.

Source: the ORIGINAL MCQs, i.e. tools/rocketg2_build.py's output written to data/rocketg2/oneliner_src/ (made on first
use with ROCKETG2_OUT; rocketg2_build.py with no environment still writes the original app, so the originals are
always recoverable). A source MCQ -> one-liners:
  - one per distinct TRUE fact it teaches: the true statements, A and R when true, each correct pair of a matching
    question, each item of a chronology (with its date), the key fact of a recall question; for a false statement,
    the CORRECT value its explanation gives. Only facts in the MCQ's own text, explanation and notes ("n").
  - each carries the source's lf and page; id = "o" + sha1(question + answer)[:11].

Safeguards (same as /home/user/cagroup/scripts/ca_mcqs.py):
  - one cached JSON file per API call (data/rocketg2/oneliner_raw/b<B>/r<row>/c<chunk>.json): resumable, never paid twice
  - stops at once on 401/403/insufficient_quota (and on an unknown model); backs off on 429/5xx
  - batches by topic (~12 source MCQs per call), the topic's earlier one-liners passed as ALREADY ASKED
  - code checks (item dropped and logged): 4 distinct non-empty options; valid answer index; the answer grounded in the
    source MCQ (normalised token/number overlap); no number in question/answer/explanation absent from the source;
    options of the answer's kind (years with years, numbers with numbers); no "statement/notes/the following" wording;
    no All/None of the above; the answer not given away by the question; length limits (question <= 20 words, one line;
    options <= 8 words; explanation one short line)
  - global duplicate check over the whole app (the kept Current Affairs MCQs first, then app order): the same
    normalised question, or the same answer and >= 70% shared content words
  - answer position spread A-D by a hash of the id
  - `verify`: a second, separate call (data/rocketg2/oneliner_raw/ver/..., ~15 one-liners per call, cached by item
    hash) answers each one-liner from its SOURCE MCQ (question, options, key, explanation, notes) without seeing the
    one-liner's key; a one-liner is kept only if the verifier picks the same option, says exactly one option is
    correct and flags no issue (two_correct, none_correct, not_in_source, trivial, garbled, giveaway)

    export OPENAI_API_KEY=...         # never printed or committed
    python3 tools/rocketg2_oneliner.py pilot [--workers 6]    # ~25 calls over books 1-5 (~300 source MCQs)
    python3 tools/rocketg2_oneliner.py run   [--workers 6] [--max-calls N]
    python3 tools/rocketg2_oneliner.py verify [--workers 6] [--max-calls N]   # after run: a second reader per one-liner
    python3 tools/rocketg2_oneliner.py build [--out DIR]      # default: app/src/rocketg2/assets (replaces the MCQs)
    python3 tools/rocketg2_oneliner.py report [--out DIR]
    python3 tools/rocketg2_oneliner.py dry                    # print the first prompt, no API call

`build` turns the cached answers into data/rocketg2/oneliners.json (or DIR/oneliners.json), {source id: [one-liners]},
and runs tools/rocketg2_build.py with ROCKETG2_ONELINERS (and ROCKETG2_OUT=DIR): every source MCQ that was sent to the
API is replaced by its kept (checked and verified) one-liners on the same page; when none survives, or it was never
sent, the original MCQ stays as it is. index.json, syllabus.json, the plan, planmcq.json and the map/atlas MCQ links are recomputed by that build.
Model: OPENAI_MODEL when it is a text model (an image/audio/embedding model is ignored), else gpt-5.6-luna.
"""
import argparse, collections, unicodedata, hashlib, json, math, os, re, subprocess, sys, time, urllib.error, urllib.request
from concurrent.futures import ThreadPoolExecutor, as_completed
from threading import Event, Lock

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
os.chdir(ROOT)
D = "data/rocketg2"
SRC = f"{D}/oneliner_src"
RAW = f"{D}/oneliner_raw"
APP = "app/src/rocketg2/assets"
API = os.environ.get("OPENAI_BASE_URL", "https://api.openai.com/v1")
_m = os.environ.get("OPENAI_MODEL", "")
MODEL = _m if _m and not re.search(r"image|dall-e|tts|whisper|audio|embedding|realtime|transcribe|moderation|sora", _m) else "gpt-5.6-luna"
CHUNK = 12          # source MCQs per call
ASKED_MAX = 220     # ALREADY ASKED questions passed (most recent of the topic)
PROMPT_V = 2        # bump when the prompt changes (cached answers of an older prompt are kept, not redone; v1 = pilot)
VER_BATCH = 15      # one-liners per verify call
VER_RAW = f"{RAW}/ver"
J = lambda p: json.load(open(p, encoding="utf8"))
W = lambda p, o: open(p, "w", encoding="utf8").write(json.dumps(o, ensure_ascii=False, separators=(",", ":")))

# ------------------------------------------------------------------ prompt
SYSTEM = """You turn APPSC Group 2 exam MCQs into ONE-LINER MCQs: one short question per fact, like this:
  {"question": "What was India's infant mortality rate in 1951?", "options": ["47", "39", "146", "80"], "answer_index": 2,
   "explanation": "India's IMR was 146 per 1,000 live births in 1951, 47 in 2010 and 39 in 2014."}
  {"question": "Who captured Alluri Sitarama Raju?", "options": ["Kunchu Menon", "Major Goodall", "Rutherford", "Saunders"], ...}
  {"question": "Which body recommends the Minimum Support Price in India?", "options": ["CACP", "NITI Aayog", "FCI", "NABARD"], ...}

For each SOURCE MCQ (Q1, Q2 ...) write one one-liner per distinct TRUE fact it teaches:
- statement questions: one per TRUE statement; for a FALSE statement, one about the CORRECT value that the
  explanation or notes give (never test the false claim; skip it if the correct value is not given);
- Assertion-Reason: A and R each, when true (a false one only via its correct value as above);
- matching: one per correct pair (for a wrongly matched pair, its correct match if given);
- chronology: one per item, asking its date/period when the source gives it;
- "How many ..." / count questions: one per item that is correct;
- single-fact recall: its key fact (one, or two if the explanation adds a clearly separate fact).
Use ONLY facts stated in the source MCQ's own question, correct answer, explanation and notes. Never add a fact,
name, date or number from memory; if unsure, write fewer.

Each one-liner:
- "question": ONE line, at most 20 words, ending with "?". It must stand alone: name the scheme, person, place,
  dynasty, act, year or context. No lists, no "Which of the following", no "statements", "pairs", "Assertion",
  "notes", "the above". Do not put the answer (or its words) in the question.
- "options": 4 short options (at most 8 words each, usually 1-4), all the SAME kind as the answer (years with years,
  numbers with numbers of the same unit, people with people, places with places, dynasties with dynasties).
  Exactly one is correct; the three distractors are clearly wrong but plausible, preferably other names, years or
  values from the same topic (the other source MCQs show the topic). Four different options; never "All/None/Both
  of the above". Keep the answer's wording short (e.g. "CACP", not "The CACP recommends MSP").
- "answer_index": 0-3.
- "explanation": one short sentence (at most 25 words) stating the fact, numbers as in the source.
- "src": the source label (Q1, Q2 ...).
Do not test the same fact twice, and do not repeat anything in ALREADY ASKED (another question on the same fact
with the same answer counts as a repeat).

Quality (an item that breaks one of these is thrown away):
- SKIP trivial or obvious facts: no question whose answer can be guessed from its own words or common sense
  ("What wind conditions do hurricanes produce? Strong winds"), no restating a definition in its own words, no
  two-way choices (renewable / non-renewable, yes / no, increased / decreased with silly alternatives). Prefer what an
  aspirant must remember: names, dates, numbers, places, terms, articles, authors, causes, firsts.
- Distractors must be CLOSE and CONFUSABLE: the same category as the answer and, where possible, other entities of
  the same topic (other source MCQs, their wrong options and notes: other treaties of the same wars, other dynasties
  of the same region, other articles of the same part, neighbouring years and figures of the same unit). Never
  absurd or joke options, never an option of a different kind (no "No notice" among day counts, no text among
  numbers, no country among cities).
- Exactly one option may be right: if a second option could also be defended (a ruler with several titles, a
  sanctuary with many birds, a council held in several cities), pick distractors that are certainly wrong, or skip."""

USER = """Topic: {topic} ({book}).{asked}

SOURCE MCQs:
{items}"""


def schema():
    return {"type": "object", "additionalProperties": False, "required": ["oneliners"],
            "properties": {"oneliners": {"type": "array", "items": {
                "type": "object", "additionalProperties": False,
                "required": ["src", "question", "options", "answer_index", "explanation"],
                "properties": {"src": {"type": "string"}, "question": {"type": "string"},
                               "options": {"type": "array", "items": {"type": "string"}},
                               "answer_index": {"type": "integer"}, "explanation": {"type": "string"}}}}}}


TAG = re.compile(r"\s*\[[^\]]*ROCKET SHEET[^\]]*\]\s*$")


def src_text(q, label):
    lines = [f"{label} [{q['id']}]", q["s"].strip()]
    lines += [f"  {'ABCD'[i]}) {o}" for i, o in enumerate(q["o"])]
    lines.append(f"  Correct: {'ABCD'[q['a']]}) {q['o'][q['a']]}")
    if q.get("x"):
        lines.append(f"  Explanation: {q['x']}")
    ns = [TAG.sub("", n) for n in q.get("n") or []]
    if ns:
        lines.append("  Notes: " + " | ".join(ns))
    return "\n".join(lines)


def full_source(q):
    """all the text of a source MCQ the one-liners may draw on"""
    return " \n ".join([q["s"], " \n ".join(q["o"]), q.get("x", "")] + [TAG.sub("", n) for n in q.get("n") or []])


# ------------------------------------------------------------------ source MCQs and chunks
def ensure_src():
    if not os.path.exists(f"{SRC}/mcq5.json"):
        print("making the original MCQs (tools/rocketg2_build.py -> data/rocketg2/oneliner_src) ...", flush=True)
        os.makedirs(SRC, exist_ok=True)
        subprocess.run([sys.executable, "tools/rocketg2_build.py"], check=True, env=dict(os.environ, ROCKETG2_OUT=SRC),
                       stdout=subprocess.DEVNULL)


def load():
    """topics in app order: [(B, ri, title, [source MCQs to convert])], and the MCQs kept as they are"""
    ensure_src()
    ix = J(f"{SRC}/index.json")
    topics, kept = [], []
    for b in ix["books"]:
        B = b["id"]
        m = J(f"{SRC}/mcq{B}.json")
        for ri, r in enumerate(b["rows"]):
            qs = m["rows"].get(str(ri), [])
            ca = B == 6 or b["units"][r["u"]]["code"] == "P4"
            conv = [] if ca else [q for q in qs if not q["lf"].startswith("P4")]
            kept += [q for q in qs if q not in conv]
            if conv:
                topics.append((B, ri, r["title"], b["title"], conv))
    return topics, kept


def chunks_of(qs):
    n = math.ceil(len(qs) / CHUNK)
    return [qs[len(qs) * k // n: len(qs) * (k + 1) // n] for k in range(n)]


def raw_path(B, ri, k):
    return f"{RAW}/b{B}/r{ri:03d}/c{k:02d}.json"


# ------------------------------------------------------------------ API
class Stop(Exception):
    pass


STOP_ALL = Event()
LOCK = Lock()
CALLS = {"n": 0, "in": 0, "out": 0}


def api(system, user, retries=7, sch=None, name="oneliners"):
    key = os.environ.get("OPENAI_API_KEY")
    if not key:
        raise Stop("OPENAI_API_KEY is not set")
    body = {"model": MODEL, "messages": [{"role": "system", "content": system}, {"role": "user", "content": user}],
            "response_format": {"type": "json_schema", "json_schema": {"name": name, "strict": True, "schema": sch or schema()}}}
    if os.environ.get("OPENAI_REASONING"):
        body["reasoning_effort"] = os.environ["OPENAI_REASONING"]
    body = json.dumps(body).encode()
    for attempt in range(retries):
        if STOP_ALL.is_set():
            raise Stop("stopped")
        req = urllib.request.Request(f"{API}/chat/completions", data=body,
                                     headers={"Authorization": f"Bearer {key}", "Content-Type": "application/json"})
        try:
            with urllib.request.urlopen(req, timeout=600) as r:
                data = json.loads(r.read())
            u = data.get("usage", {})
            with LOCK:
                CALLS["n"] += 1
                CALLS["in"] += u.get("prompt_tokens", 0)
                CALLS["out"] += u.get("completion_tokens", 0)
            msg = data["choices"][0]["message"]
            if msg.get("refusal"):
                raise RuntimeError(f"refusal: {msg['refusal'][:200]}")
            return json.loads(msg["content"]), u, data.get("model", MODEL)
        except urllib.error.HTTPError as e:
            text = e.read().decode(errors="ignore")[:500]
            if e.code in (401, 403) or "insufficient_quota" in text or "billing" in text.lower():
                STOP_ALL.set()
                raise Stop(f"HTTP {e.code}: {text}")
            if e.code == 404 and "model" in text:
                STOP_ALL.set()
                raise Stop(f"model {MODEL!r} not available: {text}")
            if e.code in (429, 500, 502, 503, 504):
                time.sleep(min(120, 5 * 2 ** attempt))
                continue
            raise RuntimeError(f"HTTP {e.code}: {text}")
        except (urllib.error.URLError, TimeoutError, ConnectionError, json.JSONDecodeError):
            time.sleep(min(60, 5 * 2 ** attempt))
    raise RuntimeError(f"gave up after {retries} tries")


def prompt_for(topic, book, chunk, asked):
    items = "\n\n".join(src_text(q, f"Q{i + 1}") for i, q in enumerate(chunk))
    a = ""
    if asked:
        a = "\n\nALREADY ASKED in this topic (do not repeat):\n" + "\n".join(f"- {s}" for s in asked[-ASKED_MAX:])
    return USER.format(topic=topic, book=book, asked=a, items=items)


def do_topic(t, max_chunks=None, budget=None):
    """the topic's chunks in order (each call sees the earlier ones' questions); cached calls are not redone"""
    B, ri, title, book, qs = t
    asked, done = [], 0
    for k, ch in enumerate(chunks_of(qs)):
        if max_chunks is not None and k >= max_chunks:
            break
        p = raw_path(B, ri, k)
        ids = [q["id"] for q in ch]
        if os.path.exists(p):
            c = J(p)
            if c["src"] != ids:
                print(f"  ! {p}: source MCQs changed since it was made; left as it is (delete it to redo)", flush=True)
        else:
            if STOP_ALL.is_set():
                return done
            if budget is not None:
                with LOCK:
                    if budget["left"] <= 0:
                        return done
                    budget["left"] -= 1
            user = prompt_for(title, book, ch, asked)
            out, usage, model = api(SYSTEM, user)
            c = dict(v=PROMPT_V, model=model, src=ids, asked=len(asked), usage=usage, out=out["oneliners"])
            os.makedirs(os.path.dirname(p), exist_ok=True)
            tmp = p + ".tmp"
            W(tmp, c)
            os.replace(tmp, p)
            done += 1
            print(f"  b{B} r{ri} c{k}: {len(ch)} MCQs -> {len(c['out'])} one-liners "
                  f"({usage.get('prompt_tokens', 0)}+{usage.get('completion_tokens', 0)} tokens)", flush=True)
        asked += [x["question"] for x in c["out"]]
    return done


def run_topics(jobs, workers):
    n = 0
    with ThreadPoolExecutor(workers) as ex:
        futs = {ex.submit(do_topic, *j): j[0][:2] for j in jobs}
        for f in as_completed(futs):
            try:
                n += f.result()
            except Stop as e:
                print(f"STOPPED: {e}", flush=True)
            except Exception as e:  # noqa: BLE001 - one topic's error must not lose the others
                print(f"  ! topic {futs[f]}: {e}", flush=True)
    print(f"{n} new calls; this run: {CALLS['n']} calls, {CALLS['in']:,} prompt + {CALLS['out']:,} completion tokens; model {MODEL}")


def pilot_jobs(topics, per_book=5):
    """per book, topics at spread positions, up to 3 chunks each (so ALREADY ASKED is exercised), ~5 calls a book"""
    jobs = []
    for B in sorted({t[0] for t in topics}):
        ts = [t for t in topics if t[0] == B]
        left = per_book
        for frac in (0.15, 0.5, 0.85, 0.3, 0.7, 0.0, 1.0):
            if left <= 0:
                break
            t = ts[min(len(ts) - 1, int(frac * len(ts)))]
            if any(j[0] is t for j in jobs):
                continue
            n = min(3, left, len(chunks_of(t[4])))
            jobs.append((t, n))
            left -= n
    return jobs


# ------------------------------------------------------------------ checks
NUM = re.compile(r"\d[\d,]*(?:\.\d+)?")
STOP = set("""a an the of in on at to for by with from and or as is are was were be been being this that these those it its
which who whom what when where why how than then also only into over under about after before during between among
following statement statements correct incorrect true false consider given select code codes below above not did does do
has have had he she they his her their name named called known india indian""".split())
LEAK = re.compile(r"\b(statements?\s*\d|the statements?|this statement|which statement|statement (is|are)|(of )?the following|"
                  r"given above|of the above|the notes?\b|according to|as per the|list-?\s?i+\b|assertion|reason \(r\)|"
                  r"pairs? given|sheet|passage|the source)", re.I)
ALLNONE = re.compile(r"\b(all|none|both) of (the )?(above|these|them)\b|^\s*(all|none)\s*$|\bneither\b.*\bnor\b", re.I)
YEAR = re.compile(r"^(c\.\s*|circa\s*)?\d{3,4}(\s*(AD|BC|BCE|CE|A\.D\.|B\.C\.))?(\s*[–-]\s*\d{2,4}(\s*(AD|BC|BCE|CE))?)?$", re.I)


def norm(s):
    return re.sub(r"[^a-z0-9]+", " ", unicodedata.normalize("NFKC", s).lower()).strip()


def nums(s):
    out = set()
    for n in NUM.findall(s or ""):
        n = n.replace(",", "").rstrip(".")
        if n:
            out.add(n.lstrip("0") or "0")
    return out


def stem(w):
    return w[:5] if len(w) > 5 else w


def cwords(s):
    return {w for w in norm(s).split() if w not in STOP and len(w) > 1 and not w.isdigit()}


QUAL = re.compile(r"^(at least|at most|about|around|approximately|approx\.?|nearly|over|under|above|below|more than|less than|"
                  r"up to|upto|only|exactly|roughly|just|almost|c\.)\s+", re.I)


def kind(o):
    t = QUAL.sub("", o.strip())
    if YEAR.match(t):
        return "year"
    if re.match(r"^[~≈<>]?\s*(₹|\$|rs\.?|us\$|€|£)?\s*\d", t, re.I) and len(re.sub(r"[^A-Za-z]", "", t)) <= max(14, len(t) * 0.6):
        return "num"
    return "text"


def problems(x, src):
    """code checks on one generated one-liner (src: the source MCQ)"""
    out = []
    q, opts, a, ex = x["question"].strip(), [o.strip() for o in x["options"]], x["answer_index"], x["explanation"].strip()
    if len(opts) != 4 or any(not o for o in opts):
        return ["not 4 non-empty options"]
    if len({norm(o) for o in opts}) != 4:
        return ["duplicate options"]
    if not 0 <= a < 4:
        return ["bad answer index"]
    ans = opts[a]
    if "\n" in q or not q.endswith("?"):
        out.append("question not one line ending with ?")
    if len(q.split()) > 20:
        out.append("question > 20 words")
    if any(len(o.split()) > 8 for o in opts):
        out.append("option > 8 words")
    if "\n" in ex or len(ex.split()) > 35 or len(ex.split()) < 3:
        out.append("explanation not one short line")
    for t in [q] + opts + [ex]:
        m = LEAK.search(t)
        if m:
            out.append(f"leaked wording ({m.group(0).lower()})")
            break
    if any(ALLNONE.search(o) for o in opts):
        out.append("all/none of the above")
    ks = [kind(o) for o in opts]
    ka = ks[a]
    if ka in ("year", "num") and any(k == "text" for k in ks) or ka == "text" and any(k != "text" for k in ks) or \
            ka == "year" and any(k != "year" for k in ks):
        out.append("options of different kinds")
    st = full_source(src)
    sn = nums(st)
    extra = (nums(ans) | nums(ex) | nums(q)) - sn
    extra = {n for n in extra if not (len(n) == 1 and n in "123456789" and n not in nums(ans))}
    if nums(ans) - sn:
        out.append("answer number not in source")
    elif extra:
        out.append("number not in source")
    aw = cwords(ans)
    sw = {stem(w) for w in cwords(st)} | {w for w in norm(st).split()}
    if aw:
        hit = sum(1 for w in aw if w in sw or stem(w) in sw)
        if hit == 0 or hit / len(aw) < 0.5:
            out.append("answer not grounded in source")
    elif not nums(ans):
        if norm(ans) not in norm(st):
            out.append("answer not grounded in source")
    na = norm(ans)
    if len(na) >= 4 and re.search(r"\b" + re.escape(na) + r"\b", norm(q)):
        out.append("answer given away by the question")
    return out


def make_id(q, ans):
    return "o" + hashlib.sha1((q + ans).encode()).hexdigest()[:11]


def place(opts, a, qid):
    target = int(hashlib.sha1(qid.encode()).hexdigest(), 16) % 4
    others = [o for i, o in enumerate(opts) if i != a]
    return others[:target] + [opts[a]] + others[target:], target


class Bank:
    """kept MCQs so far: same normalised question, or same answer + >= 70% shared content words (of the smaller set)"""

    def __init__(self):
        self.stems, self.by_ans = {}, collections.defaultdict(list)

    def dup(self, s, ans):
        k = norm(s)
        if k in self.stems:
            return self.stems[k]
        w = cwords(s)
        for oid, w2 in self.by_ans.get(norm(ans), []):
            if w and w2 and len(w & w2) / min(len(w), len(w2)) >= 0.7 and min(len(w), len(w2)) >= 2:
                return oid
        return None

    def add(self, qid, s, ans):
        self.stems.setdefault(norm(s), qid)
        self.by_ans[norm(ans)].append((qid, cwords(s)))


# ------------------------------------------------------------------ assemble
def ihash(sid, x):
    return hashlib.sha1(json.dumps([sid, x["question"], x["options"], x["answer_index"]], ensure_ascii=False).encode()).hexdigest()[:16]


def candidates(topics, stats=None, drops=None, usage=None):
    """every cached one-liner that passes the code checks, in app order: (B, ri, k, source MCQ, item, item hash)"""
    stats = collections.Counter() if stats is None else stats
    drops = [] if drops is None else drops
    usage = collections.Counter() if usage is None else usage
    out, sources = [], {}
    for B, ri, title, book, qs in topics:
        for k, ch in enumerate(chunks_of(qs)):
            p = raw_path(B, ri, k)
            if not os.path.exists(p):
                continue
            c = J(p)
            if c["src"] != [q["id"] for q in ch]:
                stats["calls skipped (source changed)"] += 1
                continue
            stats["calls"] += 1
            stats[f"calls with prompt v{c.get('v', 1)}"] += 1
            usage["prompt"] += c["usage"].get("prompt_tokens", 0)
            usage["completion"] += c["usage"].get("completion_tokens", 0)
            usage["reasoning"] += (c["usage"].get("completion_tokens_details") or {}).get("reasoning_tokens", 0)
            for q in ch:
                sources[q["id"]] = (B, q)
            stats["source MCQs"] += len(ch)
            for x in c["out"]:
                stats["generated"] += 1
                m = re.fullmatch(r"\s*Q?(\d+)\s*", x["src"])
                if not m or not 1 <= int(m.group(1)) <= len(ch):
                    stats["drop: unknown src"] += 1
                    drops.append(dict(reason="unknown src", item=x, book=B))
                    continue
                src = ch[int(m.group(1)) - 1]
                GEN_FOR.add(src["id"])
                pr = problems(x, src)
                if pr:
                    stats["drop: " + pr[0]] += 1
                    drops.append(dict(reason="; ".join(pr), src=src["id"], item=x, book=B))
                    continue
                out.append((B, ri, k, src, x, ihash(src["id"], x)))
    return out, sources


GEN_FOR = set()


# ------------------------------------------------------------------ verify: a second, separate reader answers each one-liner from its source
VERIFY_SYSTEM = """You check one-line exam MCQs against the SOURCE MCQ each was made from. For each one-liner, answer it
using ONLY its source (the source question, options, correct answer, explanation and notes; not memory), then judge it.
Be strict:
- "answer_index": the option (0-3) the source makes correct, or -1 if none is.
- "exactly_one_correct": true only if the source establishes exactly one option as the answer and no other option
  could also be defended (by the source or by well-known fact).
- "issue": "none", or one of: "two_correct" (a second option is also right or defensible), "none_correct",
  "not_in_source" (the answer or the question's premise is not stated in the source), "trivial" (guessable from the
  question's own words or common sense, or absurd distractors), "garbled" (unclear, ungrammatical, options of
  different kinds), "giveaway" (the question gives the answer away).
  Note: when the source question is a FALSE statement, the fact is the CORRECT value its key/explanation gives.
- "note": one short sentence when issue is not "none", else "".
Return one verdict per one-liner, in order, with its "vid"."""


def ver_schema():
    return {"type": "object", "additionalProperties": False, "required": ["verdicts"],
            "properties": {"verdicts": {"type": "array", "items": {
                "type": "object", "additionalProperties": False,
                "required": ["vid", "answer_index", "exactly_one_correct", "issue", "note"],
                "properties": {"vid": {"type": "string"}, "answer_index": {"type": "integer"},
                               "exactly_one_correct": {"type": "boolean"},
                               "issue": {"type": "string", "enum": ["none", "two_correct", "none_correct", "not_in_source",
                                                                    "trivial", "garbled", "giveaway"]},
                               "note": {"type": "string"}}}}}}


def load_verdicts():
    v, usage, n = {}, collections.Counter(), 0
    if not os.path.isdir(VER_RAW):
        return v, usage, n
    for dp, _, fs in os.walk(VER_RAW):
        for f in sorted(fs):
            if not f.endswith(".json"):
                continue
            c = J(os.path.join(dp, f))
            n += 1
            usage["prompt"] += c["usage"].get("prompt_tokens", 0)
            usage["completion"] += c["usage"].get("completion_tokens", 0)
            usage["reasoning"] += (c["usage"].get("completion_tokens_details") or {}).get("reasoning_tokens", 0)
            for h, d in zip(c["items"], c["verdicts"]):
                v[h] = d
    return v, usage, n


def verify_prompt(batch):
    srcs = list(dict.fromkeys(b[3]["id"] for b in batch))
    lab = {s: f"S{i + 1}" for i, s in enumerate(srcs)}
    byid = {b[3]["id"]: b[3] for b in batch}
    parts = ["SOURCES:"] + [src_text(byid[s], lab[s]) for s in srcs] + ["", "ONE-LINERS:"]
    for i, b in enumerate(batch):
        x = b[4]
        parts.append(f"V{i + 1} (source {lab[b[3]['id']]}): {x['question']}\n" +
                     "\n".join(f"  {j}) {o}" for j, o in enumerate(x["options"])))
    return "\n".join(parts)


def do_verify(path, batch):
    if STOP_ALL.is_set():
        return 0
    out, usage, model = api(VERIFY_SYSTEM, verify_prompt(batch), sch=ver_schema(), name="verdicts")
    vs = out["verdicts"]
    byvid = {d["vid"].strip().upper().lstrip("V"): d for d in vs}
    verdicts = [byvid.get(str(i + 1)) or (vs[i] if i < len(vs) else None) for i in range(len(batch))]
    c = dict(model=model, items=[b[5] for b in batch], usage=usage, verdicts=verdicts)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    W(path + ".tmp", c)
    os.replace(path + ".tmp", path)
    bad = sum(1 for b, d in zip(batch, verdicts) if not ok_verdict(b[4], d))
    print(f"  verify {path[len(VER_RAW) + 1:]}: {len(batch)} one-liners, {bad} rejected "
          f"({usage.get('prompt_tokens', 0)}+{usage.get('completion_tokens', 0)} tokens)", flush=True)
    return 1


def ok_verdict(x, d):
    return bool(d) and d.get("issue") == "none" and d.get("exactly_one_correct") is True and d.get("answer_index") == x["answer_index"]


def cmd_verify(args):
    topics, kept = load()
    cands, _ = candidates(topics)
    have, _, _ = load_verdicts()
    todo = collections.defaultdict(list)
    for c in cands:
        if c[5] not in have:
            todo[c[:3]].append(c)
    jobs = []
    for (B, ri, k), items in todo.items():
        d = f"{VER_RAW}/b{B}/r{ri:03d}"
        j = 0
        for i in range(0, len(items), VER_BATCH):
            while os.path.exists(f"{d}/c{k:02d}-{j:02d}.json"):
                j += 1
            jobs.append((f"{d}/c{k:02d}-{j:02d}.json", items[i:i + VER_BATCH]))
            j += 1
    if args.max_calls:
        jobs = jobs[:args.max_calls]
    print(f"{len(cands):,} one-liners pass the code checks; {len(have):,} verified already; {len(jobs)} verify calls to make", flush=True)
    n = 0
    with ThreadPoolExecutor(args.workers) as ex:
        futs = {ex.submit(do_verify, p, b): p for p, b in jobs}
        for f in as_completed(futs):
            try:
                n += f.result()
            except Stop as e:
                print(f"STOPPED: {e}", flush=True)
            except Exception as e:  # noqa: BLE001
                print(f"  ! {futs[f]}: {e}", flush=True)
    print(f"{n} verify calls; this run: {CALLS['n']} calls, {CALLS['in']:,} prompt + {CALLS['out']:,} completion tokens; model {MODEL}")


# ------------------------------------------------------------------ assemble
def assemble(topics, kept, need_verify=True):
    """cached answers -> {source id: [one-liners]} in app order (a source with none kept is left out: it stays as it
    is in the app), with the drop log and stats"""
    bank = Bank()
    for q in kept:  # the Current Affairs MCQs stay: one-liners repeating them are dropped
        bank.add(q["id"], q["s"], q["o"][q["a"]] if 0 <= q.get("a", -1) < len(q["o"]) else "")
    drops, stats, usage, samples = [], collections.Counter(), collections.Counter(), []
    GEN_FOR.clear()
    cands, sources = candidates(topics, stats, drops, usage)
    verdicts, vusage, vcalls = load_verdicts()
    stats["verify calls"] = vcalls
    res = {sid: [] for sid in sources}
    pos = collections.Counter()
    for B, ri, k, src, x, h in cands:
        d = verdicts.get(h)
        if d is None and need_verify:
            stats["drop: not verified"] += 1
            drops.append(dict(reason="not verified", src=src["id"], item=x, book=B))
            continue
        if d is not None and not ok_verdict(x, d):
            why = d.get("issue") if d.get("issue") != "none" else (
                "verifier: not exactly one correct" if not d.get("exactly_one_correct") else "verifier picked another option")
            stats["verify: " + why] += 1
            drops.append(dict(reason="verify: " + why, note=d.get("note", ""), verifier=d.get("answer_index"), src=src["id"], item=x, book=B))
            continue
        stats["verified ok"] += d is not None
        opts = [o.strip() for o in x["options"]]
        s, ans = re.sub(r"\s+", " ", x["question"]).strip(), opts[x["answer_index"]]
        qid = make_id(s, ans)
        dd = bank.dup(s, ans)
        if dd:
            stats["drop: duplicate"] += 1
            drops.append(dict(reason=f"duplicate of {dd}", src=src["id"], item=x, book=B))
            continue
        bank.add(qid, s, ans)
        o, a = place(opts, x["answer_index"], qid)
        pos["ABCD"[a]] += 1
        ol = dict(id=qid, s=s, o=o, a=a, x=x["explanation"].strip(), lf=src["lf"])
        res[src["id"]].append(ol)
        stats["kept"] += 1
        samples.append((B, src, ol))
    stats["source MCQs with no one-liner kept"] = sum(1 for v in res.values() if not v)
    stats["source MCQs with nothing generated"] = sum(1 for k_, v in res.items() if not v and k_ not in GEN_FOR)
    res_all = res
    res = {k_: v for k_, v in res.items() if v}  # none kept: the original MCQ stays
    return res, drops, stats, usage, pos, samples, vusage, res_all


def write_report(path, stats, usage, pos, drops, samples, res, topics, vusage=None):
    by_book = collections.Counter()
    src_book = {}
    vusage = vusage or collections.Counter()
    for B, ri, title, book, qs in topics:
        for q in qs:
            src_book[q["id"]] = B
    for sid, v in res.items():
        by_book[(src_book[sid], "src")] += 1
        by_book[(src_book[sid], "orig")] += not v
        by_book[(src_book[sid], "ol")] += len(v)
    total_src = sum(len(t[4]) for t in topics)
    L = ["# Rocket Prep Group 2: one-liners report", "",
         f"Model {MODEL}. Source MCQs to convert (books 1-5, no Current Affairs): {total_src:,}; sent to the API so far: "
         f"{stats['source MCQs']:,} in {stats['calls']} calls.", "",
         f"- Generate: {stats['calls']} calls ({stats['calls with prompt v1']} pilot calls with prompt v1), {usage['prompt']:,} prompt + "
         f"{usage['completion']:,} completion tokens (of which {usage['reasoning']:,} reasoning).",
         f"- Verify: {stats['verify calls']} calls, {vusage['prompt']:,} prompt + {vusage['completion']:,} completion tokens "
         f"(of which {vusage['reasoning']:,} reasoning); {stats['verified ok']:,} one-liners passed.",
         f"- Generated {stats['generated']:,} one-liners, kept {stats['kept']:,} "
         f"({stats['kept'] / max(1, stats['source MCQs']):.2f} per source MCQ; generated {stats['generated'] / max(1, stats['source MCQs']):.2f}).",
         f"- Source MCQs with no one-liner kept: {stats['source MCQs with no one-liner kept']:,}, kept in the app as they were "
         f"({stats['source MCQs with nothing generated']:,} with nothing generated, mostly facts already asked in the topic; "
         f"the rest had every one-liner dropped by the checks or the verifier).",
         f"- Answer positions: " + ", ".join(f"{k} {pos[k]} ({pos[k] / max(1, sum(pos.values())):.0%})" for k in "ABCD"), "",
         "| Book | Source MCQs | One-liners | Ratio | Originals kept |", "|---|---|---|---|---|"]
    for B in sorted({k[0] for k in by_book}):
        L.append(f"| {B} | {by_book[(B, 'src')]:,} | {by_book[(B, 'ol')]:,} | {by_book[(B, 'ol')] / max(1, by_book[(B, 'src')]):.2f} | {by_book[(B, 'orig')]:,} |")
    L += ["", "## Drops (code checks: first reason of each item; verify: the verifier's verdict)", "", "| Reason | Items |", "|---|---|"]
    for k, v in sorted(((k, v) for k, v in stats.items() if isinstance(v, int)), key=lambda kv: -kv[1]):
        if k.startswith(("drop: ", "verify: ")):
            L.append(f"| {k} | {v} |")
    L += ["", "Dropped items are listed in oneliner_drops.jsonl next to this report.", ""]
    open(path, "w", encoding="utf8").write("\n".join(L) + "\n")
    return "\n".join(L)


def cmd_build(args):
    topics, kept = load()
    res, drops, stats, usage, pos, samples, vusage, res_all = assemble(topics, kept)
    out = args.out or APP
    side = args.out or D
    os.makedirs(side, exist_ok=True)
    W(f"{side}/oneliners.json", res)
    with open(f"{side}/oneliner_drops.jsonl", "w", encoding="utf8") as f:
        for d in drops:
            f.write(json.dumps(d, ensure_ascii=False) + "\n")
    print(write_report(f"{side}/ONELINERS.md", stats, usage, pos, drops, samples, res_all, topics, vusage))
    if args.no_app:
        return
    env = dict(os.environ, ROCKETG2_ONELINERS=f"{side}/oneliners.json")
    if args.out:
        env["ROCKETG2_OUT"] = args.out
    print(f"rocketg2_build.py -> {out} ...", flush=True)
    subprocess.run([sys.executable, "tools/rocketg2_build.py"], check=True, env=env)


def cmd_report(args):
    topics, kept = load()
    res, drops, stats, usage, pos, samples, vusage, res_all = assemble(topics, kept)
    side = args.out or D
    os.makedirs(side, exist_ok=True)
    print(write_report(f"{side}/ONELINERS.md", stats, usage, pos, drops, samples, res_all, topics, vusage))


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("cmd", choices=["pilot", "run", "verify", "build", "report", "dry"])
    ap.add_argument("--workers", type=int, default=6)
    ap.add_argument("--max-calls", type=int)
    ap.add_argument("--out", help="build/report: write here instead of app/src/rocketg2/assets (and data/rocketg2)")
    ap.add_argument("--no-app", action="store_true", help="build: only oneliners.json and the report")
    a = ap.parse_args()
    if a.cmd in ("build",):
        return cmd_build(a)
    if a.cmd == "report":
        return cmd_report(a)
    if a.cmd == "verify":
        return cmd_verify(a)
    topics, kept = load()
    print(f"{sum(len(t[4]) for t in topics):,} source MCQs in {len(topics)} topics to convert "
          f"({sum(len(chunks_of(t[4])) for t in topics)} calls); {len(kept):,} Current Affairs MCQs kept as they are; model {MODEL}")
    if a.cmd == "dry":
        t = topics[0]
        print(SYSTEM, "\n-----\n", prompt_for(t[2], t[3], chunks_of(t[4])[0], []))
        return
    budget = {"left": a.max_calls} if a.max_calls else None
    jobs = pilot_jobs(topics) if a.cmd == "pilot" else [(t, None) for t in topics]
    run_topics([(t, n, budget) for t, n in jobs], a.workers)


if __name__ == "__main__":
    main()
