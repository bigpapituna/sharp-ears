"""
2.20 strings (docs/PACKS-PLAN.md): the ukulele's and the guitar's notes, one sample per midi note, for the demo sound and the
mic's synthetic fixtures. FluidSynth renders FluidR3_GM (Frank Wen, MIT licence): program 24 (nylon guitar) for the ukulele,
25 (steel guitar) for the guitar, each note struck at velocity 100, let go at 1.8 s, cut at 2 s with a short fade, dry (no
reverb, no chorus), mono, Opus 48 kb/s in Ogg, named p<midi>.ogg like assets/samples:

    app/src/main/assets/samples-uke/p60.ogg .. p81.ogg      C4..A5 (the ukulele's 12th fret)
    app/src/main/assets/samples-guitar/p40.ogg .. p79.ogg   E2..G5

and the JVM fixtures, decoded back from those files (so the tests hear what the app plays):

    app/src/test/resources/fixtures-strings/<uke|guitar>-bank.wav   every note of the range, 0.8 s each back to back,
                                                                   24 kHz mono PCM16 (StringBank upsamples to 48 kHz)

Needs ffmpeg, numpy, and FluidSynth (FLUIDSYNTH=<fluidsynth.exe>, else C:/dev/tools/fluidsynth/*/bin/fluidsynth.exe; the
Windows build is on https://github.com/FluidSynth/fluidsynth/releases). The SF2 (SF2=<path>, else C:/dev/tools/sf2/FluidR3_GM.sf2,
downloaded there when absent, 148 MB) never goes into the repo. Run once:
    python scripts/gen_string_samples.py
"""
import glob, os, struct, subprocess, sys, tempfile, urllib.request, wave
import numpy as np

SR = 48000
NOTE_S = 2.0            # each sample's length
HOLD_S = 1.8            # the key is let go here (FluidSynth's release rings to the cut)
FADE_S = 0.15           # fade at the cut
GAP_S = 3.0             # notes are rendered this far apart in one pass, then sliced
BANK_S = 0.8            # a fixture note's length
BANK_SR = 24000
RMS_DB = -31.0          # a set's median note (its first second) sits here, near the piano's -34 (one gain per set: the notes keep their balance)
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
ASSETS = os.path.join(ROOT, "app", "src", "main", "assets")
FIXTURES = os.path.join(ROOT, "app", "src", "test", "resources", "fixtures-strings")
SF2_URL = "https://github.com/pianobooster/fluid-soundfont/releases/download/v3.1/FluidR3_GM.sf2"

# name, asset folder, GM program, midi range (both ends included)
SETS = [("uke", "samples-uke", 24, (60, 81)), ("guitar", "samples-guitar", 25, (40, 79))]


def fluidsynth() -> str:
    exe = os.environ.get("FLUIDSYNTH") or next(iter(sorted(glob.glob("C:/dev/tools/fluidsynth/*/bin/fluidsynth.exe"))), None)
    if not exe or not os.path.exists(exe):
        sys.exit("FluidSynth not found: set FLUIDSYNTH or unzip a Windows build into C:/dev/tools/fluidsynth")
    return exe


def soundfont() -> str:
    path = os.environ.get("SF2", "C:/dev/tools/sf2/FluidR3_GM.sf2")
    if not os.path.exists(path):
        os.makedirs(os.path.dirname(path), exist_ok=True)
        print(f"downloading FluidR3_GM.sf2 (148 MB) to {path}")
        urllib.request.urlretrieve(SF2_URL, path + ".part")
        os.replace(path + ".part", path)
    return path


def vlq(n: int) -> bytes:
    out = [n & 0x7F]
    n >>= 7
    while n:
        out.append(0x80 | (n & 0x7F)); n >>= 7
    return bytes(reversed(out))


def midi_file(program: int, notes) -> bytes:
    """Format 0, 1000 ticks a quarter at 60 bpm: a tick is a millisecond. Each note at i * GAP_S, held HOLD_S."""
    ev = [(0, bytes([0xC0, program]))]
    for i, m in enumerate(notes):
        ev.append((int(i * GAP_S * 1000), bytes([0x90, m, 100])))
        ev.append((int((i * GAP_S + HOLD_S) * 1000), bytes([0x80, m, 0])))
    ev.sort(key=lambda e: e[0])
    track, last = bytearray(b"\x00\xFF\x51\x03\x0F\x42\x40"), 0       # tempo: 1,000,000 us a quarter
    for t, data in ev:
        track += vlq(t - last) + data; last = t
    track += vlq(int(GAP_S * 1000)) + b"\xFF\x2F\x00"
    return b"MThd" + struct.pack(">IHHH", 6, 0, 1, 1000) + b"MTrk" + struct.pack(">I", len(track)) + bytes(track)


def render(program: int, notes, work: str) -> np.ndarray:
    mid, out = os.path.join(work, f"p{program}.mid"), os.path.join(work, f"p{program}.wav")
    open(mid, "wb").write(midi_file(program, notes))
    subprocess.run([fluidsynth(), "-ni", "-q", "-R", "0", "-C", "0", "-g", "0.5", "-r", str(SR), "-O", "s16", "-T", "wav",
                    "-F", out, soundfont(), mid], check=True, capture_output=True)
    with wave.open(out) as w:
        assert w.getframerate() == SR, w.getframerate()
        x = np.frombuffer(w.readframes(w.getnframes()), dtype="<i2").astype(np.float64) / 32768.0
        return x.reshape(-1, w.getnchannels()).mean(axis=1)


def encode(x: np.ndarray, path: str):
    pcm = (np.clip(x, -1, 1) * 32767).astype("<i2").tobytes()
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "s16le", "-ac", "1", "-ar", str(SR), "-i", "pipe:0",
                    "-c:a", "libopus", "-b:a", "48k", "-application", "audio", path], input=pcm, check=True)


def decode(path: str, rate: int) -> np.ndarray:
    pcm = subprocess.run(["ffmpeg", "-loglevel", "error", "-i", path, "-f", "s16le", "-ac", "1", "-ar", str(rate), "pipe:1"],
                         capture_output=True, check=True).stdout
    return np.frombuffer(pcm, dtype="<i2").astype(np.float64) / 32768.0


def fade(x: np.ndarray, seconds: float, rate: int) -> np.ndarray:
    n = int(seconds * rate)
    y = x.copy(); y[-n:] *= np.cos(np.linspace(0, np.pi / 2, n)) ** 2
    return y


def main():
    os.makedirs(FIXTURES, exist_ok=True)
    with tempfile.TemporaryDirectory() as work:
        for name, folder, program, (lo, hi) in SETS:
            notes = list(range(lo, hi + 1))
            audio = render(program, notes, work)
            cuts = [audio[int(i * GAP_S * SR):int(i * GAP_S * SR) + int(NOTE_S * SR)] for i in range(len(notes))]
            gain = 10 ** (RMS_DB / 20) / float(np.median([np.sqrt(np.mean(c[:SR] ** 2)) for c in cuts]))
            out = os.path.join(ASSETS, folder); os.makedirs(out, exist_ok=True)
            for f in glob.glob(os.path.join(out, "p*.ogg")): os.remove(f)
            bank = []
            for m, c in zip(notes, cuts):
                path = os.path.join(out, f"p{m}.ogg")
                encode(fade(c * gain, FADE_S, SR), path)
                back = decode(path, BANK_SR)[:int(BANK_S * BANK_SR)]
                bank.append(fade(np.pad(back, (0, int(BANK_S * BANK_SR) - len(back))), 0.08, BANK_SR))
            with wave.open(os.path.join(FIXTURES, f"{name}-bank.wav"), "wb") as w:
                w.setnchannels(1); w.setsampwidth(2); w.setframerate(BANK_SR)
                w.writeframes((np.clip(np.concatenate(bank), -1, 1) * 32767).astype("<i2").tobytes())
            size = sum(os.path.getsize(f) for f in glob.glob(os.path.join(out, "*.ogg")))
            print(f"{folder}: {len(notes)} notes {lo}..{hi}, gain {20 * np.log10(gain):+.1f} dB, {size / 1024:.0f} KB; "
                  f"fixture {os.path.getsize(os.path.join(FIXTURES, f'{name}-bank.wav')) / 1024:.0f} KB")
            assert size < 3 * 1024 * 1024, f"{folder} is over 3 MB"


if __name__ == "__main__":
    main()
