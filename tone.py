import math, wave, struct
# Pulsed, detuned two-tone buzzer with a rising sweep
rate = 44100
with wave.open('res/raw/buzzer.wav','wb') as out:
    out.setparams((1,2,rate,0,'NONE','NONE'))
    data = bytearray()
    for freq, duration, gap in [(760,.17,.06),(1060,.17,.06),(760,.17,.06),(990,.48,.23)]:
        for i in range(int(rate * duration)):
            t = i / rate
            env = min(1, t/.006,(duration-t)/.009)
            phase = 2*math.pi*(freq*t + 170*t*t)
            value = math.tanh(1.6*(math.sin(phase)+.6*math.sin(phase*1.049)+.28*math.sin(phase*3)))
            data.extend(struct.pack('<h',int(19000*env*value)))
        data.extend(bytes(2*int(rate*gap)))
    out.writeframes(data)
