import math, wave, struct

# Continuous phase through each pitch switch. The two oscillators complete
# whole cycles in 1.4 s, so the end joins directly to the next loop.
rate = 44100
phase = 0
data = bytearray()
for freq, samples in [(760, 8820), (1060, 8820), (760, 8820), (990, 35280)]:
    for _ in range(samples):
        angle = 2 * math.pi * phase / rate
        detune = 2 * math.pi * 45 * (len(data) // 2) / rate
        value = math.tanh(1.6 * (math.sin(angle) + .6 * math.sin(angle + detune)
                                 + .28 * math.sin(3 * angle)))
        data.extend(struct.pack('<h', int(19000 * value)))
        phase = (phase + freq) % rate
assert phase == 0 and (len(data) // 2 * 45) % rate == 0
with wave.open('res/raw/buzzer.wav', 'wb') as out:
    out.setparams((1, 2, rate, 0, 'NONE', 'NONE'))
    out.writeframes(data)
