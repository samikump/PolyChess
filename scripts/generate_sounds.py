import base64
import io
import math
import random
import struct
import wave
import zipfile

SAMPLE_RATE = 44100


def lowpass_filter(samples, cutoff_hz):
    """Simple 1-pole low-pass filter to remove metallic/blingy high frequencies."""
    rc = 1.0 / (2.0 * math.pi * cutoff_hz)
    dt = 1.0 / SAMPLE_RATE
    alpha = dt / (rc + dt)
    out = []
    prev = 0.0
    for s in samples:
        prev = prev + alpha * (s - prev)
        out.append(prev)
    return out


def generate_wood_knock(
    duration=0.14,
    base_freq=155.0,
    resonance_freq=340.0,
    thud_freq=85.0,
    decay=42.0,
    click_strength=0.35,
    volume=0.85,
):
    """Synthesizes a warm, dry wooden impact using damped low-mid body modes and filtered noise."""
    num_samples = int(SAMPLE_RATE * duration)
    random.seed(42)
    raw = []

    for i in range(num_samples):
        t = i / SAMPLE_RATE

        # Quick attack envelope (1.5 ms) so there's no harsh digital pop
        attack = min(1.0, t / 0.0015)

        # 1. Deep board thud (pitch drops slightly on impact like heavy hardwood)
        f_thud = thud_freq * (1.0 + 0.35 * math.exp(-t * 180.0))
        thud = math.sin(2.0 * math.pi * f_thud * t) * math.exp(-t * (decay * 0.75))

        # 2. Main wooden piece body resonance
        f_body = base_freq * (1.0 + 0.15 * math.exp(-t * 220.0))
        body = math.sin(2.0 * math.pi * f_body * t) * math.exp(-t * decay)

        # 3. Hollow wood overtone (non-harmonic ratio ~2.2x sounds like solid wood, not metal)
        overtone = (
            0.45
            * math.sin(2.0 * math.pi * resonance_freq * t)
            * math.exp(-t * (decay * 1.6))
        )

        # 4. Initial contact transient (short burst of noise)
        noise = random.uniform(-1.0, 1.0) * click_strength * math.exp(-t * 320.0)

        sample = attack * (0.45 * thud + 0.45 * body + overtone + noise)
        raw.append(sample)

    # Heavy low-pass filtering keeps the tone warm, matte, and strictly non-blingy
    warm = lowpass_filter(raw, cutoff_hz=1150.0)
    warm = lowpass_filter(warm, cutoff_hz=1600.0)

    # Normalize to target volume
    peak = max(abs(x) for x in warm) or 1.0
    return [x / peak * volume for x in warm]


def mix_events(events, total_duration):
    """Places multiple wood-knock sample lists at specific time offsets (in seconds)."""
    total_samples = int(SAMPLE_RATE * total_duration)
    buffer = [0.0] * total_samples

    for offset_sec, samples in events:
        start = int(offset_sec * SAMPLE_RATE)
        for idx, val in enumerate(samples):
            if start + idx < total_samples:
                buffer[start + idx] += val

    # Prevent clipping while keeping natural dynamics
    peak = max(abs(x) for x in buffer) or 1.0
    if peak > 0.95:
        buffer = [x / peak * 0.95 for x in buffer]
    return buffer


def samples_to_wav_bytes(samples):
    """Converts float samples [-1.0, 1.0] into 16-bit mono WAV bytes."""
    buf = io.BytesIO()
    with wave.open(buf, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)  # 16-bit PCM
        wf.setframerate(SAMPLE_RATE)
        packed = b"".join(
            struct.pack("<h", int(max(-1.0, min(1.0, s)) * 32767)) for s in samples
        )
        wf.writeframes(packed)
    return buf.getvalue()


def build_all_sounds():
    # 1. move.wav: Single clean, solid hardwood tap
    move = generate_wood_knock(
        duration=0.14, base_freq=160, resonance_freq=355, thud_freq=88, decay=45, volume=0.80
    )

    # 2. capture.wav: Quick slide/brush tap followed by a heavier, decisive slam
    brush = generate_wood_knock(
        duration=0.07, base_freq=210, resonance_freq=440, thud_freq=110, decay=75, click_strength=0.5, volume=0.45
    )
    slam = generate_wood_knock(
        duration=0.18, base_freq=135, resonance_freq=295, thud_freq=72, decay=36, click_strength=0.55, volume=0.95
    )
    capture = mix_events([(0.0, brush), (0.045, slam)], total_duration=0.24)

    # 3. castle.wav: Two distinct piece placements (King thud, then Rook clack)
    king_set = generate_wood_knock(
        duration=0.14, base_freq=145, resonance_freq=320, thud_freq=80, decay=44, volume=0.82
    )
    rook_set = generate_wood_knock(
        duration=0.15, base_freq=172, resonance_freq=380, thud_freq=92, decay=42, volume=0.85
    )
    castle = mix_events([(0.0, king_set), (0.14, rook_set)], total_duration=0.31)

    # 4. check.wav: Firm placement + tight, urgent wooden double-tap (like knocking on wood)
    tap1 = generate_wood_knock(
        duration=0.12, base_freq=185, resonance_freq=410, thud_freq=98, decay=50, volume=0.85
    )
    tap2 = generate_wood_knock(
        duration=0.14, base_freq=215, resonance_freq=470, thud_freq=112, decay=46, volume=0.90
    )
    check = mix_events([(0.0, tap1), (0.11, tap2)], total_duration=0.27)

    # 5. checkmate.wav: Dramatic heavy impact followed by two deep, resonant board knocks
    mate_slam = generate_wood_knock(
        duration=0.22, base_freq=128, resonance_freq=280, thud_freq=68, decay=32, click_strength=0.5, volume=0.95
    )
    knock_mid = generate_wood_knock(
        duration=0.16, base_freq=150, resonance_freq=330, thud_freq=82, decay=38, volume=0.75
    )
    knock_low = generate_wood_knock(
        duration=0.24, base_freq=118, resonance_freq=255, thud_freq=62, decay=28, volume=0.85
    )
    checkmate = mix_events(
        [(0.0, mate_slam), (0.18, knock_mid), (0.34, knock_low)], total_duration=0.62
    )

    # 6. draw.wav: Two even, neutral, low-energy wooden taps (mutual agreement)
    draw_tap1 = generate_wood_knock(
        duration=0.15, base_freq=155, resonance_freq=340, thud_freq=84, decay=44, click_strength=0.25, volume=0.70
    )
    draw_tap2 = generate_wood_knock(
        duration=0.17, base_freq=150, resonance_freq=330, thud_freq=82, decay=40, click_strength=0.25, volume=0.68
    )
    draw = mix_events([(0.0, draw_tap1), (0.19, draw_tap2)], total_duration=0.38)

    # 7. promote.wav: Ascending three-step wooden marimba-like knocks (pawn -> piece swap)
    step1 = generate_wood_knock(
        duration=0.12, base_freq=165, resonance_freq=360, thud_freq=90, decay=48, volume=0.72
    )
    step2 = generate_wood_knock(
        duration=0.12, base_freq=198, resonance_freq=435, thud_freq=105, decay=48, volume=0.78
    )
    step3 = generate_wood_knock(
        duration=0.18, base_freq=235, resonance_freq=515, thud_freq=122, decay=38, volume=0.90
    )
    promote = mix_events(
        [(0.0, step1), (0.09, step2), (0.18, step3)], total_duration=0.38
    )

    return {
        "capture.wav": samples_to_wav_bytes(capture),
        "castle.wav": samples_to_wav_bytes(castle),
        "check.wav": samples_to_wav_bytes(check),
        "checkmate.wav": samples_to_wav_bytes(checkmate),
        "draw.wav": samples_to_wav_bytes(draw),
        "move.wav": samples_to_wav_bytes(move),
        "promote.wav": samples_to_wav_bytes(promote),
    }


def main():
    sounds = build_all_sounds()

    zip_buffer = io.BytesIO()
    with zipfile.ZipFile(zip_buffer, "w", zipfile.ZIP_DEFLATED) as zf:
        for filename, wav_data in sounds.items():
            zf.writestr(filename, wav_data)

    b64_zip = base64.b64encode(zip_buffer.getvalue()).decode("ascii")
    data_url = f"data:application/zip;base64,{b64_zip}"

    print("Generated 7 wooden WAV files successfully.")
    print("Copy the entire link below and paste it into your browser address bar to download:\n")
    print(data_url)


if __name__ == "__main__":
    main()