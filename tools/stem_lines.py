"""Put numbered statements / pairs of an MCQ stem on their own lines (4.12).
"Consider the following statements: 1. A. 2. B. Which ...?" ->
"Consider the following statements:\n1. A.\n2. B.\nWhich ...?"   Only touches stems with 1., 2., ... in order."""
import json, re, sys
A = "app/src/group2/assets"
TAIL = re.compile(r"\s+((?:Which|How many|Select|Choose|Of the above|Code|Codes)\b.*)$", re.S)

def seq(s, labels, start=0):
    pos = []
    for lab in labels:
        m = re.compile(rf"(?:(?<=[\s:;—–-])|(?<=^)){re.escape(lab)}[.)]\s").search(s, start)
        if not m:
            break
        pos.append(m.start()); start = m.end()
    return pos


def fix_match(s):
    lower = seq(s, "abcdefgh"); upper = seq(s, "ABCDEFGH")
    let = upper if len(upper) > len(lower) else lower
    if len(let) < 2:
        return s
    num = seq(s, [str(i) for i in range(1, 10)], let[-1] + 2)
    if len(num) < 2:
        return s
    head = s[:let[0]].rstrip()
    lets = [s[a:b].strip() for a, b in zip(let, let[1:] + [num[0]])]
    sep = ""
    m = re.search(r"\s*(?:[—–;]\s*)?((?:List(?:[- ]?II)?\s*:)?)\s*$", lets[-1])
    if m:
        sep = m.group(1).strip(); lets[-1] = lets[-1][:m.start()].strip()
    nums = [s[a:b].strip() for a, b in zip(num, num[1:] + [len(s)])]
    t = TAIL.search(nums[-1]); tail = ""
    if t:
        tail = t.group(1).strip(); nums[-1] = nums[-1][:t.start()].strip()
    return "\n".join([head] + lets + ([sep] if sep else []) + nums + ([tail] if tail else []))


def fix(s):
    if "\n" in s.strip():
        return s
    if re.match(r"\s*(Match|Choose the option that correctly matches)", s, re.I):
        return fix_match(s)
    if "\n1." in s or "\n1)" in s or s.lstrip().startswith(("1.", "1)")):
        return s
    if re.search(r"List[- ]?(?:I|1)\b|\nA[.)]\s|\(A\)|\bA[.)]\s.*\bB[.)]\s", s, re.S):
        return s
    pos, n, start = [], 1, 0
    while True:
        m = re.compile(rf"(?:(?<=[\s:;—–-])|(?<=^)){n}[.)]\s").search(s, start)
        if not m:
            break
        pos.append(m.start()); start = m.end(); n += 1
    if len(pos) < 2:
        return s
    head = s[:pos[0]].rstrip()
    items = [s[a:b].strip() for a, b in zip(pos, pos[1:] + [len(s)])]
    last = items[-1]
    t = TAIL.search(last)
    tail = ""
    if t:
        tail = t.group(1).strip(); items[-1] = last[:t.start()].strip()
    out = head + "\n" + "\n".join(items) + ("\n" + tail if tail else "")
    return out

if __name__ == "__main__":
    done, ex = 0, []
    for b in range(1, 7):
        p = f"{A}/mcq{b}.json"; m = json.load(open(p))
        for qs in m["rows"].values():
            for q in qs:
                new = fix(q["s"])
                if new != q["s"]:
                    if len(ex) < 3: ex.append(new)
                    q["s"] = new; done += 1
        if "--dry" not in sys.argv:
            open(p, "w").write(json.dumps(m, ensure_ascii=False, separators=(",", ":")))
    print(done, "stems put on separate lines")
    for e in ex: print("---\n" + e)
