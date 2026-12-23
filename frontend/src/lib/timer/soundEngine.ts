import type { SoundProfile } from "../api/types";
import type { TimerEvent } from "./adaptiveTimerEngine";

interface WindowWithWebkitAudio extends Window {
  webkitAudioContext?: typeof AudioContext;
}

interface ToneSpec {
  freqStart: number;
  freqEnd?: number;
  startOffset: number;
  duration: number;
  gainPeak: number;
  type: OscillatorType;
  attack?: number;
}

interface ProfileCueBank {
  setStart: () => ToneSpec[];
  countdown: (secondsLeft: 3 | 2 | 1) => ToneSpec[];
  intraRestStart: () => ToneSpec[];
  restStart: () => ToneSpec[];
  restEnd: () => ToneSpec[];
  exerciseComplete: () => ToneSpec[];
  preview: () => ToneSpec[];
}

export function normalizeSoundProfile(
  raw: string | null | undefined
): SoundProfile {
  if (!raw) return "TACTICAL_BEEP";
  switch (raw.trim().toUpperCase()) {
    case "CLASSIC":
    case "TACTICAL_BEEP":
      return "TACTICAL_BEEP";
    case "BOXING_BELL":
      return "BOXING_BELL";
    case "DIGITAL_PRO":
    case "CLEAN_DIGITAL":
      return "CLEAN_DIGITAL";
    case "DEEP_PULSE":
      return "DEEP_PULSE";
    case "SOFT_CHIME":
      return "SOFT_CHIME";
    case "WHISTLE":
    case "GYM_WHISTLE":
      return "GYM_WHISTLE";
    case "CYBER_SYNTH":
      return "CYBER_SYNTH";
    case "ZEN_GONG":
      return "ZEN_GONG";
    default:
      return "TACTICAL_BEEP";
  }
}

function bellStrike(
  baseFreq: number,
  startOffset: number,
  duration: number,
  gain: number
): ToneSpec[] {
  return [
    {
      freqStart: baseFreq,
      startOffset,
      duration,
      gainPeak: gain,
      type: "sine",
      attack: 0.004,
    },
    {
      freqStart: baseFreq * 2.02,
      startOffset,
      duration: duration * 0.72,
      gainPeak: gain * 0.55,
      type: "triangle",
      attack: 0.003,
    },
    {
      freqStart: baseFreq * 3.41,
      startOffset,
      duration: duration * 0.45,
      gainPeak: gain * 0.3,
      type: "sine",
      attack: 0.002,
    },
  ];
}

function whistleBurst(
  baseFreq: number,
  startOffset: number,
  duration: number,
  gain: number,
  trillStep = 95
): ToneSpec[] {
  return [
    {
      freqStart: baseFreq - 120,
      freqEnd: baseFreq,
      startOffset,
      duration: Math.min(0.05, duration * 0.25),
      gainPeak: gain * 0.85,
      type: "sine",
      attack: 0.005,
    },
    {
      freqStart: baseFreq,
      freqEnd: baseFreq + trillStep,
      startOffset: startOffset + 0.03,
      duration: Math.max(0.06, duration - 0.03),
      gainPeak: gain,
      type: "sine",
      attack: 0.006,
    },
    {
      freqStart: baseFreq * 1.5,
      freqEnd: (baseFreq + trillStep) * 1.48,
      startOffset: startOffset + 0.03,
      duration: Math.max(0.06, duration - 0.04),
      gainPeak: gain * 0.22,
      type: "triangle",
      attack: 0.006,
    },
  ];
}

function gongStrike(
  baseFreq: number,
  startOffset: number,
  duration: number,
  gain: number
): ToneSpec[] {
  return [
    {
      freqStart: baseFreq,
      freqEnd: baseFreq * 0.96,
      startOffset,
      duration,
      gainPeak: gain,
      type: "sine",
      attack: 0.015,
    },
    {
      freqStart: baseFreq * 1.47,
      freqEnd: baseFreq * 1.43,
      startOffset: startOffset + 0.006,
      duration: duration * 0.8,
      gainPeak: gain * 0.42,
      type: "triangle",
      attack: 0.012,
    },
    {
      freqStart: baseFreq * 2.18,
      freqEnd: baseFreq * 2.1,
      startOffset: startOffset + 0.01,
      duration: duration * 0.55,
      gainPeak: gain * 0.22,
      type: "sine",
      attack: 0.01,
    },
  ];
}

const SOUND_PROFILES: Record<SoundProfile, ProfileCueBank> = {
  TACTICAL_BEEP: {
    setStart: () => [
      { freqStart: 523.25, startOffset: 0, duration: 0.13, gainPeak: 0.2, type: "triangle" },
      { freqStart: 783.99, startOffset: 0.11, duration: 0.2, gainPeak: 0.22, type: "triangle" },
    ],
    countdown: (secondsLeft) => [
      {
        freqStart: secondsLeft === 1 ? 880 : 660,
        startOffset: 0,
        duration: 0.095,
        gainPeak: secondsLeft === 1 ? 0.2 : 0.15,
        type: "sine",
      },
    ],
    intraRestStart: () => [
      { freqStart: 440, freqEnd: 415.3, startOffset: 0, duration: 0.19, gainPeak: 0.16, type: "sine" },
    ],
    restStart: () => [
      { freqStart: 587.33, startOffset: 0, duration: 0.15, gainPeak: 0.17, type: "sine" },
      { freqStart: 392.0, startOffset: 0.14, duration: 0.24, gainPeak: 0.15, type: "sine" },
    ],
    restEnd: () => [
      { freqStart: 659.25, startOffset: 0, duration: 0.09, gainPeak: 0.19, type: "triangle" },
      { freqStart: 880.0, startOffset: 0.11, duration: 0.14, gainPeak: 0.22, type: "triangle" },
    ],
    exerciseComplete: () => [
      { freqStart: 523.25, startOffset: 0, duration: 0.22, gainPeak: 0.18, type: "triangle" },
      { freqStart: 659.25, startOffset: 0.14, duration: 0.24, gainPeak: 0.19, type: "triangle" },
      { freqStart: 783.99, startOffset: 0.28, duration: 0.36, gainPeak: 0.22, type: "triangle" },
    ],
    preview: () => [
      { freqStart: 523.25, startOffset: 0, duration: 0.12, gainPeak: 0.2, type: "triangle" },
      { freqStart: 659.25, startOffset: 0.11, duration: 0.14, gainPeak: 0.21, type: "triangle" },
      { freqStart: 783.99, startOffset: 0.23, duration: 0.26, gainPeak: 0.22, type: "triangle" },
    ],
  },

  BOXING_BELL: {
    setStart: () => [
      ...bellStrike(680, 0, 0.52, 0.22),
      ...bellStrike(680, 0.16, 0.56, 0.2),
    ],
    countdown: (secondsLeft) =>
      bellStrike(secondsLeft === 1 ? 820 : 540, 0, 0.18, 0.16),
    intraRestStart: () => bellStrike(480, 0, 0.32, 0.17),
    restStart: () => [
      ...bellStrike(520, 0, 0.42, 0.19),
      ...bellStrike(440, 0.15, 0.48, 0.16),
    ],
    restEnd: () => [
      ...bellStrike(720, 0, 0.32, 0.21),
      ...bellStrike(720, 0.13, 0.38, 0.22),
    ],
    exerciseComplete: () => [
      ...bellStrike(680, 0, 0.26, 0.22),
      ...bellStrike(680, 0.16, 0.28, 0.22),
      ...bellStrike(760, 0.32, 0.7, 0.24),
    ],
    preview: () => [
      ...bellStrike(680, 0, 0.36, 0.22),
      ...bellStrike(720, 0.18, 0.52, 0.22),
    ],
  },

  CLEAN_DIGITAL: {
    setStart: () => [
      { freqStart: 1046.5, startOffset: 0, duration: 0.065, gainPeak: 0.14, type: "square", attack: 0.004 },
      { freqStart: 1318.5, startOffset: 0.085, duration: 0.065, gainPeak: 0.14, type: "square", attack: 0.004 },
      { freqStart: 1567.98, startOffset: 0.17, duration: 0.14, gainPeak: 0.16, type: "square", attack: 0.004 },
    ],
    countdown: (secondsLeft) => [
      {
        freqStart: secondsLeft === 1 ? 1760 : 1174.66,
        startOffset: 0,
        duration: 0.06,
        gainPeak: secondsLeft === 1 ? 0.15 : 0.11,
        type: "square",
        attack: 0.003,
      },
    ],
    intraRestStart: () => [
      { freqStart: 932.33, freqEnd: 783.99, startOffset: 0, duration: 0.1, gainPeak: 0.12, type: "sawtooth", attack: 0.004 },
    ],
    restStart: () => [
      { freqStart: 987.77, startOffset: 0, duration: 0.075, gainPeak: 0.12, type: "square", attack: 0.004 },
      { freqStart: 739.99, startOffset: 0.095, duration: 0.13, gainPeak: 0.12, type: "square", attack: 0.004 },
    ],
    restEnd: () => [
      { freqStart: 1396.91, startOffset: 0, duration: 0.06, gainPeak: 0.15, type: "square", attack: 0.003 },
      { freqStart: 1760, startOffset: 0.08, duration: 0.11, gainPeak: 0.16, type: "square", attack: 0.003 },
    ],
    exerciseComplete: () => [
      { freqStart: 1046.5, startOffset: 0, duration: 0.07, gainPeak: 0.14, type: "square", attack: 0.004 },
      { freqStart: 1318.5, startOffset: 0.085, duration: 0.07, gainPeak: 0.14, type: "square", attack: 0.004 },
      { freqStart: 1567.98, startOffset: 0.17, duration: 0.07, gainPeak: 0.15, type: "square", attack: 0.004 },
      { freqStart: 2093, startOffset: 0.255, duration: 0.2, gainPeak: 0.16, type: "square", attack: 0.004 },
    ],
    preview: () => [
      { freqStart: 1174.66, startOffset: 0, duration: 0.06, gainPeak: 0.13, type: "square", attack: 0.003 },
      { freqStart: 1567.98, startOffset: 0.085, duration: 0.06, gainPeak: 0.14, type: "square", attack: 0.003 },
      { freqStart: 2093, startOffset: 0.17, duration: 0.14, gainPeak: 0.15, type: "square", attack: 0.003 },
    ],
  },

  DEEP_PULSE: {
    setStart: () => [
      { freqStart: 165, freqEnd: 110, startOffset: 0, duration: 0.22, gainPeak: 0.28, type: "sine", attack: 0.005 },
      { freqStart: 246.94, freqEnd: 196, startOffset: 0.16, duration: 0.26, gainPeak: 0.24, type: "triangle", attack: 0.005 },
    ],
    countdown: (secondsLeft) => [
      {
        freqStart: secondsLeft === 1 ? 260 : 170,
        freqEnd: secondsLeft === 1 ? 180 : 120,
        startOffset: 0,
        duration: 0.14,
        gainPeak: secondsLeft === 1 ? 0.26 : 0.2,
        type: "sine",
        attack: 0.005,
      },
    ],
    intraRestStart: () => [
      { freqStart: 196, freqEnd: 130.8, startOffset: 0, duration: 0.24, gainPeak: 0.22, type: "sine", attack: 0.008 },
    ],
    restStart: () => [
      { freqStart: 220, freqEnd: 146.8, startOffset: 0, duration: 0.22, gainPeak: 0.24, type: "sine", attack: 0.006 },
      { freqStart: 146.8, freqEnd: 98, startOffset: 0.18, duration: 0.3, gainPeak: 0.22, type: "sine", attack: 0.006 },
    ],
    restEnd: () => [
      { freqStart: 196, startOffset: 0, duration: 0.12, gainPeak: 0.24, type: "triangle", attack: 0.004 },
      { freqStart: 293.66, startOffset: 0.13, duration: 0.2, gainPeak: 0.26, type: "triangle", attack: 0.004 },
    ],
    exerciseComplete: () => [
      { freqStart: 146.8, startOffset: 0, duration: 0.22, gainPeak: 0.25, type: "sine", attack: 0.006 },
      { freqStart: 220, startOffset: 0.16, duration: 0.24, gainPeak: 0.25, type: "triangle", attack: 0.006 },
      { freqStart: 293.66, startOffset: 0.32, duration: 0.42, gainPeak: 0.26, type: "triangle", attack: 0.006 },
    ],
    preview: () => [
      { freqStart: 180, freqEnd: 120, startOffset: 0, duration: 0.2, gainPeak: 0.26, type: "sine", attack: 0.005 },
      { freqStart: 260, freqEnd: 220, startOffset: 0.18, duration: 0.26, gainPeak: 0.24, type: "triangle", attack: 0.005 },
    ],
  },

  SOFT_CHIME: {
    setStart: () => [
      { freqStart: 440, startOffset: 0, duration: 0.34, gainPeak: 0.14, type: "sine", attack: 0.035 },
      { freqStart: 659.25, startOffset: 0.12, duration: 0.42, gainPeak: 0.14, type: "sine", attack: 0.035 },
    ],
    countdown: (secondsLeft) => [
      {
        freqStart: secondsLeft === 1 ? 659.25 : 523.25,
        startOffset: 0,
        duration: 0.16,
        gainPeak: secondsLeft === 1 ? 0.14 : 0.11,
        type: "sine",
        attack: 0.02,
      },
    ],
    intraRestStart: () => [
      { freqStart: 392.0, freqEnd: 349.23, startOffset: 0, duration: 0.3, gainPeak: 0.12, type: "sine", attack: 0.03 },
    ],
    restStart: () => [
      { freqStart: 523.25, startOffset: 0, duration: 0.28, gainPeak: 0.13, type: "sine", attack: 0.03 },
      { freqStart: 392.0, startOffset: 0.16, duration: 0.38, gainPeak: 0.12, type: "sine", attack: 0.035 },
    ],
    restEnd: () => [
      { freqStart: 587.33, startOffset: 0, duration: 0.26, gainPeak: 0.14, type: "sine", attack: 0.025 },
      { freqStart: 880, startOffset: 0.14, duration: 0.36, gainPeak: 0.15, type: "sine", attack: 0.03 },
    ],
    exerciseComplete: () => [
      { freqStart: 440, startOffset: 0, duration: 0.38, gainPeak: 0.13, type: "sine", attack: 0.035 },
      { freqStart: 554.37, startOffset: 0.16, duration: 0.42, gainPeak: 0.14, type: "sine", attack: 0.035 },
      { freqStart: 659.25, startOffset: 0.32, duration: 0.56, gainPeak: 0.15, type: "sine", attack: 0.04 },
    ],
    preview: () => [
      { freqStart: 440, startOffset: 0, duration: 0.3, gainPeak: 0.14, type: "sine", attack: 0.035 },
      { freqStart: 659.25, startOffset: 0.15, duration: 0.44, gainPeak: 0.15, type: "sine", attack: 0.04 },
    ],
  },

  GYM_WHISTLE: {
    setStart: () => whistleBurst(2750, 0, 0.26, 0.14, 140),
    countdown: (secondsLeft) =>
      whistleBurst(secondsLeft === 1 ? 3050 : 2550, 0, 0.1, 0.11, 60),
    intraRestStart: () => whistleBurst(2450, 0, 0.14, 0.11, -110),
    restStart: () => [
      ...whistleBurst(2650, 0, 0.12, 0.12, -90),
      ...whistleBurst(2350, 0.15, 0.16, 0.11, -120),
    ],
    restEnd: () => [
      ...whistleBurst(2700, 0, 0.11, 0.13, 120),
      ...whistleBurst(2950, 0.14, 0.18, 0.14, 140),
    ],
    exerciseComplete: () => [
      ...whistleBurst(2650, 0, 0.11, 0.12, 90),
      ...whistleBurst(2800, 0.14, 0.11, 0.13, 100),
      ...whistleBurst(3000, 0.28, 0.32, 0.15, 160),
    ],
    preview: () => [
      ...whistleBurst(2750, 0, 0.13, 0.13, 110),
      ...whistleBurst(2950, 0.16, 0.2, 0.14, 140),
    ],
  },

  CYBER_SYNTH: {
    setStart: () => [
      { freqStart: 329.63, freqEnd: 659.25, startOffset: 0, duration: 0.14, gainPeak: 0.15, type: "sawtooth", attack: 0.004 },
      { freqStart: 659.25, freqEnd: 987.77, startOffset: 0.12, duration: 0.18, gainPeak: 0.16, type: "triangle", attack: 0.004 },
    ],
    countdown: (secondsLeft) => [
      {
        freqStart: secondsLeft === 1 ? 987.77 : 659.25,
        freqEnd: secondsLeft === 1 ? 1318.5 : 739.99,
        startOffset: 0,
        duration: 0.085,
        gainPeak: secondsLeft === 1 ? 0.16 : 0.12,
        type: "sawtooth",
        attack: 0.004,
      },
    ],
    intraRestStart: () => [
      { freqStart: 587.33, freqEnd: 440, startOffset: 0, duration: 0.16, gainPeak: 0.13, type: "sawtooth", attack: 0.005 },
    ],
    restStart: () => [
      { freqStart: 659.25, freqEnd: 493.88, startOffset: 0, duration: 0.14, gainPeak: 0.14, type: "sawtooth", attack: 0.005 },
      { freqStart: 493.88, freqEnd: 329.63, startOffset: 0.13, duration: 0.22, gainPeak: 0.13, type: "triangle", attack: 0.005 },
    ],
    restEnd: () => [
      { freqStart: 493.88, freqEnd: 783.99, startOffset: 0, duration: 0.1, gainPeak: 0.15, type: "sawtooth", attack: 0.004 },
      { freqStart: 783.99, freqEnd: 1174.66, startOffset: 0.11, duration: 0.16, gainPeak: 0.16, type: "triangle", attack: 0.004 },
    ],
    exerciseComplete: () => [
      { freqStart: 440, freqEnd: 659.25, startOffset: 0, duration: 0.14, gainPeak: 0.14, type: "sawtooth", attack: 0.004 },
      { freqStart: 659.25, freqEnd: 880, startOffset: 0.13, duration: 0.15, gainPeak: 0.15, type: "sawtooth", attack: 0.004 },
      { freqStart: 880, freqEnd: 1318.5, startOffset: 0.26, duration: 0.3, gainPeak: 0.17, type: "triangle", attack: 0.004 },
    ],
    preview: () => [
      { freqStart: 392, freqEnd: 659.25, startOffset: 0, duration: 0.13, gainPeak: 0.14, type: "sawtooth", attack: 0.004 },
      { freqStart: 659.25, freqEnd: 987.77, startOffset: 0.13, duration: 0.2, gainPeak: 0.16, type: "triangle", attack: 0.004 },
    ],
  },

  ZEN_GONG: {
    setStart: () => gongStrike(196, 0, 0.72, 0.22),
    countdown: (secondsLeft) =>
      gongStrike(secondsLeft === 1 ? 329.63 : 246.94, 0, 0.22, 0.15),
    intraRestStart: () => gongStrike(220, 0, 0.45, 0.17),
    restStart: () => [
      ...gongStrike(246.94, 0, 0.5, 0.18),
      ...gongStrike(164.81, 0.18, 0.65, 0.17),
    ],
    restEnd: () => [
      ...gongStrike(261.63, 0, 0.36, 0.19),
      ...gongStrike(329.63, 0.16, 0.5, 0.21),
    ],
    exerciseComplete: () => [
      ...gongStrike(196, 0, 0.45, 0.19),
      ...gongStrike(261.63, 0.2, 0.55, 0.2),
      ...gongStrike(329.63, 0.4, 0.9, 0.23),
    ],
    preview: () => gongStrike(220, 0, 0.68, 0.22),
  },
};

export class TimerSoundEngine {
  private ctx: AudioContext | null = null;
  private muted = false;
  private profile: SoundProfile = "TACTICAL_BEEP";

  private getAudioContext(): AudioContext | null {
    if (typeof window === "undefined") {
      return null;
    }
    if (this.ctx) {
      return this.ctx;
    }
    const win = window as WindowWithWebkitAudio;
    const AudioCtx = window.AudioContext ?? win.webkitAudioContext;
    if (!AudioCtx) {
      return null;
    }
    try {
      this.ctx = new AudioCtx();
      return this.ctx;
    } catch {
      return null;
    }
  }

  public setMuted(muted: boolean): void {
    this.muted = muted;
  }

  public isMuted(): boolean {
    return this.muted;
  }

  public setProfile(profile: SoundProfile | string): void {
    this.profile = normalizeSoundProfile(profile);
  }

  public getProfile(): SoundProfile {
    return this.profile;
  }

  public unlock(): void {
    const ctx = this.getAudioContext();
    if (!ctx) return;
    if (ctx.state === "suspended") {
      void ctx.resume().catch(() => {});
    }
  }

  private scheduleTones(
    tones: ToneSpec[],
    options?: { ignoreMute?: boolean }
  ): void {
    if (this.muted && !options?.ignoreMute) return;
    const ctx = this.getAudioContext();
    if (!ctx) return;

    if (ctx.state === "suspended") {
      void ctx.resume().catch(() => {});
    }

    const baseTime = ctx.currentTime + 0.008;

    for (const tone of tones) {
      try {
        const osc = ctx.createOscillator();
        const gain = ctx.createGain();

        const t0 = baseTime + tone.startOffset;
        const attack =
          tone.attack ?? Math.min(0.014, Math.max(0.003, tone.duration * 0.25));
        const tEnd = t0 + tone.duration;

        osc.type = tone.type;
        osc.frequency.setValueAtTime(tone.freqStart, t0);
        if (tone.freqEnd && tone.freqEnd !== tone.freqStart) {
          osc.frequency.exponentialRampToValueAtTime(
            Math.max(40, tone.freqEnd),
            tEnd
          );
        }

        gain.gain.setValueAtTime(0.0001, t0);
        gain.gain.linearRampToValueAtTime(tone.gainPeak, t0 + attack);
        gain.gain.exponentialRampToValueAtTime(0.0001, tEnd);

        osc.connect(gain);
        gain.connect(ctx.destination);

        osc.start(t0);
        osc.stop(tEnd + 0.025);
      } catch {
        // Ignore transient oscillator errors on unsupported hardware
      }
    }
  }

  private getBank(profile?: SoundProfile): ProfileCueBank {
    const resolved = normalizeSoundProfile(profile ?? this.profile);
    return SOUND_PROFILES[resolved] ?? SOUND_PROFILES.TACTICAL_BEEP;
  }

  public playSetStart(): void {
    this.scheduleTones(this.getBank().setStart());
  }

  public playCountdown(secondsLeft: 3 | 2 | 1): void {
    this.scheduleTones(this.getBank().countdown(secondsLeft));
  }

  public playIntraRestStart(): void {
    this.scheduleTones(this.getBank().intraRestStart());
  }

  public playRestStart(): void {
    this.scheduleTones(this.getBank().restStart());
  }

  public playRestEnd(): void {
    this.scheduleTones(this.getBank().restEnd());
  }

  public playExerciseComplete(): void {
    this.scheduleTones(this.getBank().exerciseComplete());
  }

  public playPreview(profile?: SoundProfile): void {
    this.unlock();
    this.scheduleTones(this.getBank(profile).preview(), { ignoreMute: true });
  }

  public playForEvent(event: TimerEvent): void {
    switch (event.type) {
      case "COUNTDOWN_TICK":
        this.playCountdown(event.secondsLeft);
        break;
      case "WORK_STARTED":
        this.playSetStart();
        break;
      case "INTRA_REST_STARTED":
        this.playIntraRestStart();
        break;
      case "REST_STARTED":
        this.playRestStart();
        break;
      case "REST_ENDED":
        this.playRestEnd();
        break;
      case "EXERCISE_COMPLETED":
        this.playExerciseComplete();
        break;
      case "SET_COMPLETED":
        break;
    }
  }

  public playForEvents(events: TimerEvent[]): void {
    if (events.length === 0) return;

    if (events.some((e) => e.type === "EXERCISE_COMPLETED")) {
      this.playExerciseComplete();
      return;
    }
    if (events.some((e) => e.type === "REST_ENDED")) {
      this.playRestEnd();
      return;
    }
    if (events.some((e) => e.type === "WORK_STARTED")) {
      this.playSetStart();
      return;
    }
    if (events.some((e) => e.type === "INTRA_REST_STARTED")) {
      this.playIntraRestStart();
      return;
    }
    if (events.some((e) => e.type === "REST_STARTED")) {
      this.playRestStart();
      return;
    }

    const countdown = events.find(
      (e): e is Extract<TimerEvent, { type: "COUNTDOWN_TICK" }> =>
        e.type === "COUNTDOWN_TICK"
    );
    if (countdown) {
      this.playCountdown(countdown.secondsLeft);
    }
  }
}

export const timerSoundEngine = new TimerSoundEngine();
