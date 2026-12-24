import assert from "node:assert/strict";
import { describe, it } from "node:test";
import {
  type AdaptiveTimerConfig,
  type AdaptiveTimerState,
  type TimerEvent,
  adjustCurrentPhaseSeconds,
  advancePhase,
  computeCadenceWorkSeconds,
  computeWarmupRampSets,
  createConfigFromWorkoutItem,
  createInitialState,
  decodeCadenceText,
  formatTimerClock,
  getRestSecondsForSet,
  getTechniquePhaseCue,
  getTimerSnapshot,
  pause,
  reset,
  resume,
  start,
  tick,
  updateConfig,
} from "./adaptiveTimerEngine.ts";

function runSteps(
  initial: AdaptiveTimerState,
  timestamps: number[]
): { state: AdaptiveTimerState; events: TimerEvent[] } {
  let state = initial;
  const events: TimerEvent[] = [];
  for (const t of timestamps) {
    const res = tick(state, t);
    state = res.state;
    events.push(...res.events);
  }
  return { state, events };
}

describe("AdaptiveTimerEngine", () => {
  it("STANDARD: runs PREPARE -> [WORK <-> REST] -> COMPLETED with exact payloads", () => {
    const cfg = createConfigFromWorkoutItem({
      setMode: "STANDARD",
      setsCount: 2,
      workSeconds: 10,
      restSeconds: 15,
      intraRestSeconds: null,
      clustersPerSet: null,
    });

    assert.equal(cfg.workSeconds, 10);
    assert.equal(cfg.restSeconds, 15);
    assert.equal(cfg.clustersPerSet, 1);
    assert.equal(cfg.timedWork, true);
    assert.equal(cfg.trainingTechnique, "STRAIGHT_SETS");

    const t0 = 1_000_000;
    const started = start(createInitialState(cfg), t0);
    assert.equal(started.state.phase, "PREPARE");
    assert.equal(started.state.status, "RUNNING");

    const s1 = tick(started.state, t0 + 3_000);
    assert.equal(s1.state.phase, "WORK");
    assert.equal(s1.state.currentSet, 1);
    assert.ok(s1.events.some((e) => e.type === "WORK_STARTED" && e.setNumber === 1));

    const r1 = tick(s1.state, t0 + 13_000);
    assert.equal(r1.state.phase, "REST");
    const set1Evt = r1.events.find(
      (e): e is Extract<TimerEvent, { type: "SET_COMPLETED" }> =>
        e.type === "SET_COMPLETED"
    );
    assert.ok(set1Evt);
    assert.equal(set1Evt.setNumber, 1);
    assert.equal(set1Evt.setMode, "STANDARD");
    assert.equal(set1Evt.trainingTechnique, "STRAIGHT_SETS");
    assert.equal(set1Evt.workSecondsActual, 10);
    assert.equal(set1Evt.restSecondsActual, 0);
    assert.equal(set1Evt.clustersCompleted, 1);
    assert.ok(r1.events.some((e) => e.type === "REST_STARTED"));

    const s2 = tick(r1.state, t0 + 28_000);
    assert.equal(s2.state.phase, "WORK");
    assert.equal(s2.state.currentSet, 2);
    assert.ok(s2.events.some((e) => e.type === "REST_ENDED"));
    assert.ok(s2.events.some((e) => e.type === "WORK_STARTED" && e.setNumber === 2));

    const done = tick(s2.state, t0 + 38_000);
    assert.equal(done.state.phase, "COMPLETED");
    assert.equal(done.state.status, "COMPLETED");

    const set2Evt = done.events.find(
      (e): e is Extract<TimerEvent, { type: "SET_COMPLETED" }> =>
        e.type === "SET_COMPLETED"
    );
    assert.ok(set2Evt);
    assert.equal(set2Evt.setNumber, 2);
    assert.equal(set2Evt.workSecondsActual, 10);
    assert.equal(set2Evt.restSecondsActual, 15);

    const exDone = done.events.find(
      (e): e is Extract<TimerEvent, { type: "EXERCISE_COMPLETED" }> =>
        e.type === "EXERCISE_COMPLETED"
    );
    assert.ok(exDone);
    assert.equal(exDone.totalSetsCompleted, 2);
    assert.equal(exDone.totalWorkSeconds, 20);
    assert.equal(exDone.totalRestSeconds, 15);
  });

  it("CLUSTER: runs intra-set micro-rests between clusters and main rest between sets", () => {
    const cfg = createConfigFromWorkoutItem({
      setMode: "CLUSTER",
      trainingTechnique: "CLUSTER_SET",
      setsCount: 2,
      workSeconds: null,
      restSeconds: 60,
      intraRestSeconds: 10,
      clustersPerSet: 3,
    });
    assert.equal(cfg.workSeconds, 18);
    assert.equal(cfg.clustersPerSet, 3);
    assert.equal(cfg.intraRestSeconds, 10);

    const t0 = 0;
    let { state } = start(createInitialState(cfg), t0);

    const c1 = tick(state, 3_000);
    assert.equal(c1.state.phase, "WORK");
    assert.equal(c1.state.currentCluster, 1);
    assert.equal(getTechniquePhaseCue(c1.state).title, "Cluster 1/3");

    const ir1 = tick(c1.state, 21_000);
    assert.equal(ir1.state.phase, "INTRA_REST");
    assert.ok(ir1.events.some((e) => e.type === "INTRA_REST_STARTED" && e.nextClusterNumber === 2));

    const c2 = tick(ir1.state, 31_000);
    assert.equal(c2.state.phase, "WORK");
    assert.equal(c2.state.currentCluster, 2);

    const ir2 = tick(c2.state, 49_000);
    assert.equal(ir2.state.phase, "INTRA_REST");
    assert.ok(ir2.events.some((e) => e.type === "INTRA_REST_STARTED" && e.nextClusterNumber === 3));

    const c3 = tick(ir2.state, 59_000);
    assert.equal(c3.state.phase, "WORK");
    assert.equal(c3.state.currentCluster, 3);

    const endSet1 = tick(c3.state, 77_000);
    assert.equal(endSet1.state.phase, "REST");
    const set1 = endSet1.events.find(
      (e): e is Extract<TimerEvent, { type: "SET_COMPLETED" }> =>
        e.type === "SET_COMPLETED"
    );
    assert.ok(set1);
    assert.equal(set1.setNumber, 1);
    assert.equal(set1.workSecondsActual, 54);
    assert.equal(set1.intraRestSecondsActual, 20);
    assert.equal(set1.clustersCompleted, 3);
    assert.equal(set1.setMode, "CLUSTER");
    assert.equal(set1.trainingTechnique, "CLUSTER_SET");

    state = endSet1.state;
    const finished = tick(state, 211_000);
    assert.equal(finished.state.phase, "COMPLETED");
    assert.equal(finished.state.completedSetsCount, 2);
  });

  it("MYO_REPS: runs Activation Set -> 12s micro-pause -> Myo Mini-Sets with accurate cues", () => {
    const cfg = createConfigFromWorkoutItem({
      setMode: "REST_PAUSE",
      trainingTechnique: "MYO_REPS",
      setsCount: 1,
      workSeconds: 20,
      restSeconds: 90,
      intraRestSeconds: null,
      clustersPerSet: null,
    });
    assert.equal(cfg.clustersPerSet, 4);
    assert.equal(cfg.intraRestSeconds, 12);

    let { state } = start(createInitialState(cfg), 0);
    state = tick(state, 3_000).state;
    assert.equal(state.phase, "WORK");
    assert.equal(state.currentCluster, 1);
    assert.match(getTechniquePhaseCue(state).title, /Ativação/i);

    const microPause = tick(state, 23_000);
    assert.equal(microPause.state.phase, "INTRA_REST");
    assert.equal(microPause.state.phaseDurationMs, 12_000);
    assert.match(getTechniquePhaseCue(microPause.state).title, /Micro-pausa/i);

    const miniSet1 = tick(microPause.state, 35_000);
    assert.equal(miniSet1.state.phase, "WORK");
    assert.equal(miniSet1.state.currentCluster, 2);
    assert.match(getTechniquePhaseCue(miniSet1.state).title, /Myo Mini-Série 1/i);
  });

  it("ASCENDING_PYRAMID & REVERSE_PYRAMID: dynamically scale rest between sets", () => {
    const ascCfg = createConfigFromWorkoutItem({
      setMode: "STANDARD",
      trainingTechnique: "ASCENDING_PYRAMID",
      setsCount: 3,
      workSeconds: 10,
      restSeconds: 90,
      intraRestSeconds: null,
      clustersPerSet: null,
    });
    assert.equal(getRestSecondsForSet(ascCfg, 1), 90);
    assert.equal(getRestSecondsForSet(ascCfg, 2), 105);
    assert.equal(getRestSecondsForSet(ascCfg, 3), 120);

    const { state } = start(createInitialState(ascCfg), 0);
    // Prep 3s -> S1 WORK 10s (13s) -> REST 1 = 90s (ends 103s) -> S2 WORK 10s (113s) -> REST 2 = 105s (ends 218s)
    const rest1 = tick(state, 13_000);
    assert.equal(rest1.state.phase, "REST");
    assert.equal(rest1.state.phaseDurationMs, 90_000);

    const rest2 = tick(rest1.state, 113_000);
    assert.equal(rest2.state.phase, "REST");
    assert.equal(rest2.state.phaseDurationMs, 105_000);

    const revCfg = createConfigFromWorkoutItem({
      setMode: "STANDARD",
      trainingTechnique: "REVERSE_PYRAMID",
      setsCount: 4,
      workSeconds: 10,
      restSeconds: 120,
      intraRestSeconds: null,
      clustersPerSet: null,
    });
    assert.equal(getRestSecondsForSet(revCfg, 1), 120);
    assert.equal(getRestSecondsForSet(revCfg, 2), 105);
    assert.equal(getRestSecondsForSet(revCfg, 3), 90);
    assert.equal(getRestSecondsForSet(revCfg, 10), 60); // floored at 60s
  });

  it("TEMPO_TRAINING / cadence cues & BFR / WAVE_LOADING labels work accurately", () => {
    assert.equal(
      decodeCadenceText("3-1-1-0"),
      "DESCIDA 3s · PAUSA 1s · SUBIDA 1s"
    );
    assert.equal(
      decodeCadenceText("4-2-X-1"),
      "DESCIDA 4s · PAUSA 2s · SUBIDA EXPLOSIVA · TOPO 1s"
    );

    const tempoCfg = createConfigFromWorkoutItem({
      setMode: "STANDARD",
      trainingTechnique: "TEMPO_TRAINING",
      cadence: "3-1-1-0",
      setsCount: 2,
      workSeconds: 30,
      restSeconds: 60,
      intraRestSeconds: null,
      clustersPerSet: null,
    });
    const startedTempo = tick(start(createInitialState(tempoCfg), 0).state, 3_000);
    const tempoCue = getTechniquePhaseCue(startedTempo.state);
    assert.equal(tempoCue.cadenceGuide, "DESCIDA 3s · PAUSA 1s · SUBIDA 1s");

    const bfrCfg = createConfigFromWorkoutItem({
      setMode: "STANDARD",
      trainingTechnique: "BFR",
      setsCount: 4,
      workSeconds: 20,
      restSeconds: 30,
      intraRestSeconds: null,
      clustersPerSet: null,
    });
    const bfrSet1 = tick(start(createInitialState(bfrCfg), 0).state, 3_000);
    assert.match(getTechniquePhaseCue(bfrSet1.state).title, /30 reps/);
    const bfrSet2 = tick(bfrSet1.state, 53_000);
    assert.match(getTechniquePhaseCue(bfrSet2.state).title, /15 reps/);
  });

  it("REST_PAUSE: defaults to 2 mini-blocks with intra-rest and completes cleanly", () => {
    const cfg = createConfigFromWorkoutItem({
      setMode: "REST_PAUSE",
      setsCount: 1,
      workSeconds: null,
      restSeconds: 90,
      intraRestSeconds: null,
      clustersPerSet: null,
    });
    assert.equal(cfg.workSeconds, 35);
    assert.equal(cfg.intraRestSeconds, 15);
    assert.equal(cfg.clustersPerSet, 2);

    let { state } = start(createInitialState(cfg), 0);
    state = tick(state, 3_000).state;
    const intra = tick(state, 38_000);
    assert.equal(intra.state.phase, "INTRA_REST");
    const block2 = tick(intra.state, 53_000);
    assert.equal(block2.state.phase, "WORK");
    assert.equal(block2.state.currentCluster, 2);
    const done = tick(block2.state, 88_000);
    assert.equal(done.state.phase, "COMPLETED");
  });

  it("DROPSET: defaults to 2 drops with quick plate-change interval", () => {
    const cfg = createConfigFromWorkoutItem({
      setMode: "DROPSET",
      setsCount: 1,
      workSeconds: null,
      restSeconds: 90,
      intraRestSeconds: null,
      clustersPerSet: null,
    });
    assert.equal(cfg.workSeconds, 25);
    assert.equal(cfg.intraRestSeconds, 10);
    assert.equal(cfg.clustersPerSet, 2);

    let { state } = start(createInitialState(cfg), 0);
    state = tick(state, 3_000).state;
    const dropPause = tick(state, 28_000);
    assert.equal(dropPause.state.phase, "INTRA_REST");
    const drop2 = tick(dropPause.state, 38_000);
    assert.equal(drop2.state.phase, "WORK");
    assert.equal(drop2.state.currentCluster, 2);
    const done = tick(drop2.state, 63_000);
    assert.equal(done.state.phase, "COMPLETED");
  });

  it("EMOM: early advance converts remaining round into REST and auto-starts next round at exact boundary", () => {
    const cfg = createConfigFromWorkoutItem({
      setMode: "EMOM",
      setsCount: 2,
      workSeconds: null,
      restSeconds: 99,
      intraRestSeconds: null,
      clustersPerSet: null,
    });
    assert.equal(cfg.workSeconds, 60);
    assert.equal(cfg.timedWork, true);

    const t0 = 10_000;
    let { state } = start(createInitialState(cfg), t0);
    state = tick(state, t0 + 3_000).state;
    const earlyRest = advancePhase(state, t0 + 28_000);
    assert.equal(earlyRest.state.phase, "REST");
    assert.equal(earlyRest.state.phaseTargetEndMs, t0 + 63_000);

    const round2 = tick(earlyRest.state, t0 + 63_000);
    assert.equal(round2.state.phase, "WORK");
    assert.equal(round2.state.currentSet, 2);

    const finished = tick(round2.state, t0 + 123_000);
    assert.equal(finished.state.phase, "COMPLETED");
  });

  it("AMRAP: forces timedWork=true with 300s default and supports multi-round rest", () => {
    const cfg = createConfigFromWorkoutItem({
      setMode: "AMRAP",
      setsCount: 2,
      workSeconds: null,
      restSeconds: 60,
      intraRestSeconds: null,
      clustersPerSet: null,
    });
    const patched = updateConfig(
      createInitialState(cfg),
      { timedWork: false },
      0
    );
    assert.equal(patched.state.config.timedWork, true);

    let { state } = start(patched.state, 0);
    state = tick(state, 3_000).state;
    const rest = tick(state, 303_000);
    assert.equal(rest.state.phase, "REST");
    const r2 = tick(rest.state, 363_000);
    assert.equal(r2.state.currentSet, 2);
    const done = tick(r2.state, 663_000);
    assert.equal(done.state.phase, "COMPLETED");
  });

  it("CUSTOM: supports manual stopwatch WORK (timedWork=false) with automatic countdown REST", () => {
    const cfg: AdaptiveTimerConfig = {
      setMode: "CUSTOM",
      setsCount: 2,
      workSeconds: 45,
      restSeconds: 30,
      intraRestSeconds: 0,
      clustersPerSet: 1,
      timedWork: false,
      prepareSeconds: 3,
    };

    let { state } = start(createInitialState(cfg), 0);
    state = tick(state, 3_000).state;
    const stillWorking = tick(state, 123_000);
    const snap = getTimerSnapshot(stillWorking.state, 123_000);
    assert.equal(snap.isManualWork, true);
    assert.equal(snap.elapsedMs, 120_000);

    const rest = advancePhase(stillWorking.state, 123_000);
    assert.equal(rest.state.phase, "REST");
    const set2 = tick(rest.state, 153_000);
    const done = advancePhase(set2.state, 195_000);
    assert.equal(done.state.phase, "COMPLETED");
  });

  it("handles multi-second background tab jumps and pause/resume without drift", () => {
    const cfg: AdaptiveTimerConfig = {
      setMode: "STANDARD",
      setsCount: 3,
      workSeconds: 20,
      restSeconds: 30,
      intraRestSeconds: 0,
      clustersPerSet: 1,
      timedWork: true,
      prepareSeconds: 3,
    };

    const { state: s0 } = start(createInitialState(cfg), 0);
    const jumped = tick(s0, 80_000);
    assert.equal(jumped.state.phase, "REST");
    assert.equal(jumped.state.completedSetsCount, 2);

    const paused = pause(jumped.state, 90_000);
    assert.equal(paused.state.status, "PAUSED");
    const resumed = resume(paused.state, 190_000);
    assert.equal(resumed.state.status, "RUNNING");

    const done = tick(resumed.state, 300_000);
    assert.equal(done.state.phase, "COMPLETED");
  });

  it("emits 3, 2, 1 COUNTDOWN_TICK events exactly once per second and formats MM:SS", () => {
    const cfg: AdaptiveTimerConfig = {
      setMode: "STANDARD",
      setsCount: 1,
      workSeconds: 5,
      restSeconds: 0,
      intraRestSeconds: 0,
      clustersPerSet: 1,
      timedWork: true,
      prepareSeconds: 3,
    };

    const started = start(createInitialState(cfg), 0);
    const stamps: number[] = [];
    for (let t = 50; t <= 8_050; t += 50) {
      stamps.push(t);
    }
    const { events } = runSteps(started.state, stamps);
    const allEvents = [...started.events, ...events];

    const workTicks = allEvents
      .filter(
        (e): e is Extract<TimerEvent, { type: "COUNTDOWN_TICK" }> =>
          e.type === "COUNTDOWN_TICK" && e.phase === "WORK"
      )
      .map((e) => e.secondsLeft);

    assert.deepEqual(workTicks, [3, 2, 1]);
    assert.equal(formatTimerClock(65_000), "01:05");
    assert.equal(formatTimerClock(2_420, { showTenths: true }), "00:02.5");
    assert.equal(reset(cfg).status, "IDLE");
  });

  it("localizes cadence and technique phase cues cleanly in pt-BR, en, and es", () => {
    assert.equal(
      decodeCadenceText("3-1-X-0", "en"),
      "LOWER 3s · PAUSE 1s · LIFT EXPLOSIVE"
    );
    assert.equal(
      decodeCadenceText("3-1-X-1", "es"),
      "BAJADA 3s · PAUSA 1s · SUBIDA EXPLOSIVA · ARRIBA 1s"
    );

    const cfg = createConfigFromWorkoutItem({
      setMode: "REST_PAUSE",
      trainingTechnique: "MYO_REPS",
      setsCount: 1,
      workSeconds: 20,
      restSeconds: 90,
      intraRestSeconds: null,
      clustersPerSet: null,
    });
    const active = tick(start(createInitialState(cfg), 0).state, 3_000).state;
    assert.match(getTechniquePhaseCue(active, "en").title, /Activation Set/i);
    assert.match(getTechniquePhaseCue(active, "es").title, /Serie de Activación/i);
    assert.match(getTimerSnapshot(active, 3_000, "en").nextPhaseLabel, /Myo Micro-Pause/i);
    assert.match(getTimerSnapshot(active, 3_000, "es").nextPhaseLabel, /Micro-pausa Myo/i);
  });

  it("dynamically adapts set work duration to exercise type, reps target, and X-X-X-X cadence", () => {
    const slowBench = createConfigFromWorkoutItem({
      setMode: "STANDARD",
      trainingTechnique: "TEMPO_TRAINING",
      cadence: "3-1-1-0",
      repsTarget: "8-12",
      exerciseName: "Barbell Bench Press",
      setsCount: 3,
      workSeconds: 40, // legacy tight value gets upgraded automatically
      restSeconds: 120,
      intraRestSeconds: null,
      clustersPerSet: null,
    });
    // 12 reps * (5 + 0.5)s + 12s compound buffer = 78 -> rounded up to 80s
    assert.equal(slowBench.workSeconds, 80);

    const unilateralCurl = computeCadenceWorkSeconds({
      repsTarget: "10-12",
      cadence: "2-0-1-0",
      setMode: "STANDARD",
      exerciseName: "Rosca Alternada com Halteres",
      restSeconds: 60,
    });
    // 12 * 3.5 * 1.7 + 8 = 79.4 -> 80s
    assert.equal(unilateralCurl, 80);

    const isoPlank = computeCadenceWorkSeconds({
      repsTarget: "40-50s",
      cadence: null,
      setMode: "STANDARD",
      exerciseName: "Prancha",
      restSeconds: 60,
    });
    assert.equal(isoPlank, 55);
  });

  it("supports live -15s/+15s rest adjustments and progressive warm-up ramps", () => {
    const cfg = createConfigFromWorkoutItem({
      setMode: "STANDARD",
      setsCount: 2,
      workSeconds: 10,
      restSeconds: 60,
      intraRestSeconds: null,
      clustersPerSet: null,
    });
    let state = start(createInitialState(cfg), 0).state;
    // PREPARE 3s -> WORK 10s -> REST 60s (starts at 13_000, ends at 73_000)
    state = tick(state, 13_000).state;
    assert.equal(state.phase, "REST");

    // Add +15s at t=23_000 (remaining was 50s -> becomes 65s)
    const extended = adjustCurrentPhaseSeconds(state, 15, 23_000);
    assert.equal(extended.phaseTargetEndMs, 88_000);

    // Subtract -15s at t=23_000 -> back to 50s
    const trimmed = adjustCurrentPhaseSeconds(extended, -15, 23_000);
    assert.equal(trimmed.phaseTargetEndMs, 73_000);

    // Warm-up ramps
    assert.equal(computeWarmupRampSets(15, "KG").length, 0);
    const heavyRamp = computeWarmupRampSets(80, "KG");
    assert.equal(heavyRamp.length, 3);
    assert.equal(heavyRamp[0].weight, 40);
    assert.equal(heavyRamp[1].weight, 55);
    assert.equal(heavyRamp[2].weight, 67.5);
  });
});
