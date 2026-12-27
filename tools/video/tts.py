"""Microsoft's Indian English neural voice (en-IN-PrabhatNeural) through edge-tts, with the session's proxy CA."""
import asyncio, os, ssl, time

CA = "/root/.ccr/ca-bundle.crt"
if os.path.exists(CA):
    import certifi
    certifi.where = lambda: CA
    _orig = ssl.create_default_context
    ssl.create_default_context = lambda *a, **k: _orig(cafile=CA)
import edge_tts

VOICE, RATE = "en-IN-PrabhatNeural", "-6%"


def say(text, out, voice=VOICE, rate=RATE, tries=12):
    for k in range(tries):
        try:
            # a request the service leaves hanging is dropped after 45 s and tried again
            asyncio.run(asyncio.wait_for(edge_tts.Communicate(text, voice, rate=rate).save(out), timeout=45))
            if os.path.getsize(out) > 1000:
                return
        except Exception as e:  # the service drops a connection now and then
            err = e
        time.sleep(2 + 3 * k)
    raise RuntimeError(f"no audio for: {text[:60]}")
