import React, { useCallback, useRef } from "react";
import { View, type StyleProp, type ViewStyle } from "react-native";
import { useTutorial } from "../contexts/TutorialContext";

interface TutorialTargetProps {
  id: string;
  style?: StyleProp<ViewStyle>;
  children: React.ReactNode;
}

/**
 * Marks an interactive button/control as a measurable spotlight target
 * for the guided tab-by-tab app tutorial and re-syncs layout immediately when active.
 */
export function TutorialTarget({ id, style, children }: TutorialTargetProps) {
  const { registerTarget, isActive, currentStep, remeasureActiveTarget } =
    useTutorial();
  const nodeRef = useRef<View | null>(null);

  const handleRef = useCallback(
    (node: View | null) => {
      nodeRef.current = node;
      registerTarget(id, node);
    },
    [id, registerTarget]
  );

  const handleLayout = useCallback(() => {
    if (isActive && currentStep?.targetId === id) {
      remeasureActiveTarget();
    }
  }, [isActive, currentStep?.targetId, id, remeasureActiveTarget]);

  return (
    <View
      ref={handleRef}
      collapsable={false}
      onLayout={handleLayout}
      style={style}
    >
      {children}
    </View>
  );
}
