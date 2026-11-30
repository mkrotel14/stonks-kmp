"""Generate the project's short Android voice cues from original sine tones."""

import math
from pathlib import Path
import struct
import wave

RATE = 24_000
OUTPUT = Path(__file__).resolve().parents[1] / "androidApp/src/main/res/raw"
CUES = {
    "voice_connect": (523.25, 783.99, 1046.50),
    "voice_disconnect": (783.99, 587.33, 392.00),
    "microphone_mute": (554.37, 440.00),
    "microphone_unmute": (440.00, 659.25),
    "headphones_deafen": (659.25, 466.16, 349.23),
    "headphones_undeafen": (349.23, 493.88, 698.46),
}


def cue(frequencies):
    tone_samples = int(RATE * 0.085)
    gap = bytes(2 * int(RATE * 0.010))
    notes = []
    for frequency in frequencies:
        note = bytearray()
        for frame in range(tone_samples):
            time = frame / RATE
            phase = math.tau * frequency * time
            attack = min(1.0, time / 0.008)
            release = (1 - frame / tone_samples) ** 1.5
            sample = (math.sin(phase) + 0.12 * math.sin(2 * phase)) * attack * release
            note.extend(struct.pack("<h", round(sample * 5500)))
        notes.append(note)
    return gap.join(notes)


if __name__ == "__main__":
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for name, frequencies in CUES.items():
        with wave.open(str(OUTPUT / f"{name}.wav"), "wb") as output:
            output.setparams((1, 2, RATE, 0, "NONE", "not compressed"))
            output.writeframes(cue(frequencies))
