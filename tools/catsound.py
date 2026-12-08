"""Tổng hợp tiếng mèo mặc định (ngắn, nhẹ) – âm thanh gốc, tự tạo.
Muốn tiếng thật: dùng nút "Dùng tiếng mèo nhà mình" trong app."""
import numpy as np, wave, sys, os

FS = 22050

def interp(points, n):
    t = np.linspace(0, 1, n)
    xs, ys = zip(*points)
    return np.interp(t, xs, ys)

def lowpass(x, cutoff):
    spec = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1 / FS)
    spec *= 1 / (1 + (f / cutoff) ** 4)
    return np.fft.irfft(spec, len(x))

def voice(dur, f0_pts, f1_pts, env_pts, rolloff=1.9, trill=0.0, cutoff=3500):
    n = int(FS * dur)
    t = np.arange(n) / FS
    f0 = interp(f0_pts, n)
    F1 = interp(f1_pts, n)
    phase = 2 * np.pi * np.cumsum(f0) / FS
    out = np.zeros(n)
    for k in range(1, 12):
        fk = k * f0
        # một formant mềm + suy giảm mạnh theo bậc hoạ âm → tiếng tròn, không rè
        g = (0.35 + 1 / (1 + ((fk - F1) / 350) ** 2)) / k ** rolloff
        out += g * np.sin(k * phase)
    if trill:
        out *= 1 - trill * (0.5 + 0.5 * np.sin(2 * np.pi * 28 * t)) * interp([(0, 1), (0.6, 1), (1, 0)], n)
    out *= interp(env_pts, n) ** 1.5
    out = lowpass(out, cutoff)
    return out / np.max(np.abs(out))

def purr(dur=1.4):
    rng = np.random.default_rng(3)
    n = int(FS * dur)
    t = np.arange(n) / FS
    pulses = (0.5 + 0.5 * np.sin(2 * np.pi * 25 * t)) ** 4
    noise = lowpass(rng.standard_normal(n), 180)
    noise /= np.max(np.abs(noise))
    out = (noise + 0.2 * np.sin(2 * np.pi * 50 * t)) * pulses
    out *= interp([(0, 0), (0.1, 1), (0.45, 0.8), (0.5, 0.4), (0.56, 0.9), (0.92, 0.8), (1, 0)], n)
    return out / np.max(np.abs(out))

def save(name, x, gain):
    fade = int(0.01 * FS)
    x = x.copy(); x[:fade] *= np.linspace(0, 1, fade); x[-fade:] *= np.linspace(1, 0, fade)
    x = np.concatenate([np.zeros(int(0.01 * FS)), x * gain, np.zeros(int(0.03 * FS))])
    with wave.open(name, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(FS)
        w.writeframes((np.clip(x, -1, 1) * 32767).astype("<i2").tobytes())

out = sys.argv[1]
for f in os.listdir(out):
    if f.startswith("meow") or f.startswith("cat_"):
        os.remove(os.path.join(out, f))
# "mew" mèo con: ngắn, cao, cong nhẹ
save(os.path.join(out, "cat_mew.wav"),
     voice(0.26, [(0, 820), (0.45, 1020), (1, 880)], [(0, 900), (0.5, 1500), (1, 1100)],
           [(0, 0), (0.15, 1), (0.6, 0.9), (1, 0)]), 0.55)
# "mew" thứ hai, thấp hơn một chút
save(os.path.join(out, "cat_mew2.wav"),
     voice(0.3, [(0, 700), (0.4, 900), (1, 760)], [(0, 800), (0.5, 1300), (1, 950)],
           [(0, 0), (0.2, 1), (0.65, 0.85), (1, 0)]), 0.55)
# "mrrp" chào hỏi: rung đầu rồi lên giọng
save(os.path.join(out, "cat_mrrp.wav"),
     voice(0.24, [(0, 430), (0.6, 560), (1, 720)], [(0, 600), (1, 1000)],
           [(0, 0), (0.15, 1), (0.8, 0.9), (1, 0)], rolloff=2.2, trill=0.7, cutoff=2500), 0.6)
save(os.path.join(out, "purr.wav"), purr(), 0.7)
print("ok")
