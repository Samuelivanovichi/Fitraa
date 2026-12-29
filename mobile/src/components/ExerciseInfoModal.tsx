import React, { useEffect, useState } from "react";
import {
  ActivityIndicator,
  Pressable,
  StyleSheet,
  Text,
  View,
} from "react-native";
import { Edit3 } from "lucide-react-native";
import { useTheme } from "../contexts/ThemeContext";
import { AppSheetModal } from "./AppModal";
import { ExerciseGif } from "./ExerciseGif";
import { exercisesApi } from "../lib/endpoints";
import {
  classifyExerciseSpec,
  resolveItemRoleClient,
  SPORTS_BY_CODE,
} from "../lib/exerciseIntelligence";
import {
  decodeCadence,
  formatBodyPart,
  formatEquipment,
  formatSeconds,
  formatTargetMuscle,
  formatTechniqueShort,
} from "../lib/format";
import type {
  ExerciseDetail,
  ExerciseSnapshot,
  TrainingTechnique,
  WorkoutItemRole,
} from "../lib/types";

export interface ExerciseInfoTarget {
  exerciseId: string;
  setsCount?: number;
  repsTarget?: string;
  restSeconds?: number;
  trainingTechnique?: TrainingTechnique;
  itemRole?: WorkoutItemRole;
  cadence?: string | null;
  notes?: string | null;
  exercise?: ExerciseSnapshot | null;
}

interface ExerciseInfoModalProps {
  item: ExerciseInfoTarget | null;
  onClose: () => void;
  onEditPress?: () => void;
}

/**
 * Educational detail modal opened on tapping any exercise card in
 * Routine Editor or Plan Preview: GIF, Para que serve, Sobre,
 * Orientação, Músculos secundários e Como executar passo a passo.
 */
export function ExerciseInfoModal({
  item,
  onClose,
  onEditPress,
}: ExerciseInfoModalProps) {
  const { colors } = useTheme();
  const [fetchedDetail, setFetchedDetail] = useState<ExerciseDetail | null>(null);
  const [loadingDetail, setLoadingDetail] = useState(false);

  const snap = item?.exercise ?? null;
  const needsRemoteDetail =
    Boolean(item?.exerciseId) &&
    (!snap ||
      (!snap.purposePt && !snap.explanationPt && (!snap.instructionsPt || snap.instructionsPt.length === 0)));

  useEffect(() => {
    let active = true;
    setFetchedDetail(null);
    if (!item || !needsRemoteDetail) {
      setLoadingDetail(false);
      return;
    }
    setLoadingDetail(true);
    void exercisesApi
      .getById(item.exerciseId)
      .then((d) => {
        if (active) setFetchedDetail(d);
      })
      .catch(() => undefined)
      .finally(() => {
        if (active) setLoadingDetail(false);
      });
    return () => {
      active = false;
    };
  }, [item?.exerciseId, needsRemoteDetail]);

  const ex = fetchedDetail ?? snap;
  const itemRole = resolveItemRoleClient(item);
  const spec = classifyExerciseSpec(ex);
  const isJointCare = itemRole === "MOBILITY";
  const isWarmup = itemRole === "WARMUP";

  const cadenceLabel = decodeCadence(
    item?.cadence,
    ex?.nameEn || ex?.namePt
  );

  return (
    <AppSheetModal
      visible={Boolean(item)}
      onClose={onClose}
      title={ex?.namePt || "Detalhes do exercício"}
      subtitle={
        ex
          ? `${formatBodyPart(ex.bodyPart)} · ${formatTargetMuscle(ex.targetMuscle)} · ${formatEquipment(ex.equipment)}`
          : undefined
      }
      centered
    >
      {item ? (
        <View style={{ gap: 13 }}>
          <View style={{ alignItems: "center" }}>
            <ExerciseGif
              externalId={ex?.externalId}
              mediaUrl={ex?.mediaUrl}
              size={205}
            />
          </View>

          {item.setsCount && item.repsTarget ? (
            <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
              {isJointCare ? (
                <View
                  style={[
                    styles.pill,
                    { backgroundColor: `${colors.success}20`, borderColor: `${colors.success}66` },
                  ]}
                >
                  <Text style={{ color: colors.success, fontSize: 11, fontWeight: "800" }}>
                    MOBILIDADE
                  </Text>
                </View>
              ) : isWarmup ? (
                <View
                  style={[
                    styles.pill,
                    { backgroundColor: `${colors.warning}20`, borderColor: `${colors.warning}66` },
                  ]}
                >
                  <Text style={{ color: colors.warning, fontSize: 11, fontWeight: "800" }}>
                    AQUECIMENTO
                  </Text>
                </View>
              ) : null}
              <View
                style={[
                  styles.pill,
                  { backgroundColor: colors.accentSoft, borderColor: `${colors.accent}44` },
                ]}
              >
                <Text style={{ color: colors.accent, fontSize: 11.5, fontWeight: "800" }}>
                  {item.setsCount} × {item.repsTarget}
                  {item.restSeconds ? ` · ${formatSeconds(item.restSeconds)}` : ""}
                </Text>
              </View>
              {item.trainingTechnique ? (
                <View
                  style={[
                    styles.pill,
                    { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
                  ]}
                >
                  <Text style={{ color: colors.inkSecondary, fontSize: 11, fontWeight: "700" }}>
                    {formatTechniqueShort(item.trainingTechnique)}
                  </Text>
                </View>
              ) : null}
              {cadenceLabel ? (
                <View
                  style={[
                    styles.pill,
                    { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
                  ]}
                >
                  <Text style={{ color: colors.accent, fontSize: 11, fontWeight: "700" }}>
                    {cadenceLabel}
                  </Text>
                </View>
              ) : null}
            </View>
          ) : null}

          {ex ? (
            <View style={{ gap: 7 }}>
              <Text style={{ color: colors.inkMuted, fontSize: 11, fontWeight: "800" }}>
                ESPECIFICAÇÕES E TRANSFERÊNCIA
              </Text>
              <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
                <View
                  style={[
                    styles.pill,
                    {
                      backgroundColor:
                        spec.roleTone === "mobility"
                          ? `${colors.success}1C`
                          : spec.roleTone === "athlete"
                            ? `${colors.warning}1E`
                            : colors.accentSoft,
                      borderColor:
                        spec.roleTone === "mobility"
                          ? `${colors.success}55`
                          : spec.roleTone === "athlete"
                            ? `${colors.warning}55`
                            : `${colors.accent}44`,
                    },
                  ]}
                >
                  <Text
                    style={{
                      color:
                        spec.roleTone === "mobility"
                          ? colors.success
                          : spec.roleTone === "athlete"
                            ? colors.warning
                            : colors.accent,
                      fontSize: 11,
                      fontWeight: "800",
                    }}
                  >
                    {spec.roleBadgeLabel} · {spec.granularGroupLabel}
                  </Text>
                </View>
                {spec.benefitHints.map((hint, idx) => (
                  <View
                    key={idx}
                    style={[
                      styles.pill,
                      { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
                    ]}
                  >
                    <Text style={{ color: colors.ink, fontSize: 11, fontWeight: "700" }}>
                      {hint}
                    </Text>
                  </View>
                ))}
              </View>
              {spec.sportCodes.length > 0 ? (
                <Text style={{ color: colors.inkMuted, fontSize: 11.5 }}>
                  Ótimo para:{" "}
                  <Text style={{ color: colors.inkSecondary, fontWeight: "700" }}>
                    {spec.sportCodes
                      .map((c) => SPORTS_BY_CODE[c]?.shortName)
                      .filter(Boolean)
                      .join(" · ")}
                  </Text>
                </Text>
              ) : null}
            </View>
          ) : null}

          {loadingDetail ? (
            <ActivityIndicator color={colors.accent} style={{ paddingVertical: 14 }} />
          ) : null}

          {ex?.purposePt ? (
            <View
              style={[
                styles.infoBox,
                { backgroundColor: colors.canvas, borderColor: colors.border },
              ]}
            >
              <Text style={{ color: colors.accent, fontSize: 11, fontWeight: "800" }}>
                PARA QUE SERVE
              </Text>
              <Text style={{ color: colors.ink, fontSize: 13, lineHeight: 19, marginTop: 3 }}>
                {ex.purposePt}
              </Text>
              {ex.explanationPt && ex.explanationPt !== ex.purposePt ? (
                <Text
                  style={{
                    color: colors.inkSecondary,
                    fontSize: 12.5,
                    lineHeight: 18.5,
                    marginTop: 6,
                  }}
                >
                  {ex.explanationPt}
                </Text>
              ) : null}
            </View>
          ) : ex?.explanationPt ? (
            <View
              style={[
                styles.infoBox,
                { backgroundColor: colors.canvas, borderColor: colors.border },
              ]}
            >
              <Text style={{ color: colors.accent, fontSize: 11, fontWeight: "800" }}>
                SOBRE O EXERCÍCIO
              </Text>
              <Text
                style={{
                  color: colors.inkSecondary,
                  fontSize: 12.5,
                  lineHeight: 18.5,
                  marginTop: 3,
                }}
              >
                {ex.explanationPt}
              </Text>
            </View>
          ) : null}

          {item.notes ? (
            <View
              style={[
                styles.infoBox,
                {
                  backgroundColor: isJointCare ? `${colors.success}14` : colors.surfaceAlt,
                  borderColor: isJointCare ? `${colors.success}55` : colors.border,
                },
              ]}
            >
              <Text
                style={{
                  color: isJointCare ? colors.success : colors.accent,
                  fontSize: 11,
                  fontWeight: "800",
                }}
              >
                {isJointCare ? "CUIDADO ARTICULAR E MOBILIDADE" : "ORIENTAÇÃO DO EXERCÍCIO"}
              </Text>
              <Text style={{ color: colors.ink, fontSize: 12.5, lineHeight: 18, marginTop: 3 }}>
                {item.notes}
              </Text>
            </View>
          ) : null}

          {(ex?.secondaryMuscles?.length ?? 0) > 0 ? (
            <View style={{ gap: 5 }}>
              <Text style={{ color: colors.inkMuted, fontSize: 11, fontWeight: "800" }}>
                MÚSCULOS AUXILIARES
              </Text>
              <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
                {ex!.secondaryMuscles.map((m, idx) => (
                  <View
                    key={idx}
                    style={[
                      styles.pill,
                      { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
                    ]}
                  >
                    <Text style={{ color: colors.inkSecondary, fontSize: 11, fontWeight: "600" }}>
                      {formatTargetMuscle(m)}
                    </Text>
                  </View>
                ))}
              </View>
            </View>
          ) : null}

          {(ex?.instructionsPt?.length ?? 0) > 0 ? (
            <View style={{ gap: 6 }}>
              <Text style={{ color: colors.inkSecondary, fontSize: 12, fontWeight: "800" }}>
                Como executar
              </Text>
              {ex!.instructionsPt.map((step, idx) => (
                <Text
                  key={idx}
                  style={{ color: colors.inkSecondary, fontSize: 13, lineHeight: 19 }}
                >
                  {idx + 1}. {step}
                </Text>
              ))}
            </View>
          ) : null}

          {onEditPress ? (
            <Pressable
              onPress={onEditPress}
              style={[
                styles.editBtn,
                { backgroundColor: colors.accentSoft, borderColor: `${colors.accent}44` },
              ]}
            >
              <Edit3 size={15} color={colors.accent} />
              <Text style={{ color: colors.accent, fontSize: 13.5, fontWeight: "800" }}>
                Editar séries, descanso ou técnica
              </Text>
            </Pressable>
          ) : null}
        </View>
      ) : null}
    </AppSheetModal>
  );
}

const styles = StyleSheet.create({
  pill: {
    borderRadius: 9,
    borderWidth: 1,
    paddingHorizontal: 8,
    paddingVertical: 4,
  },
  infoBox: {
    borderRadius: 15,
    borderWidth: 1,
    padding: 13,
  },
  editBtn: {
    height: 44,
    borderRadius: 13,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 7,
    marginTop: 2,
  },
});
