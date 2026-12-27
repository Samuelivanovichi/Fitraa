import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Animated, View, type StyleProp, type ViewStyle } from "react-native";
import {
  Gesture,
  GestureDetector,
  type ComposedGesture,
  type GestureType,
} from "react-native-gesture-handler";
import { useTheme } from "../contexts/ThemeContext";
import { fitraaNative } from "../lib/nativeBridge";

export type CardGesture = ComposedGesture | GestureType;

interface DraggableCardSurfaceProps {
  gesture: CardGesture;
  style?: StyleProp<ViewStyle>;
  children: React.ReactNode;
}

/**
 * Direct native wrapper for GestureDetector with collapsable={false}
 * so Android never flattens away the touch target view.
 */
export function DraggableCardSurface({
  gesture,
  style,
  children,
}: DraggableCardSurfaceProps) {
  return (
    <GestureDetector gesture={gesture}>
      <View collapsable={false} style={style}>
        {children}
      </View>
    </GestureDetector>
  );
}

interface ReorderableItemWrapperProps<T> {
  item: T;
  itemKey: string;
  index: number;
  canReorder: boolean;
  isDragging: boolean;
  dragTranslateY: Animated.Value;
  onMeasureHeight: (key: string, height: number) => void;
  onStartDrag: (key: string, index: number, absoluteY: number) => void;
  onMoveDrag: (absoluteY: number) => void;
  onEndDrag: () => void;
  onTapItem?: (item: T) => void;
  renderRow: (params: {
    item: T;
    index: number;
    isDragging: boolean;
    cardGesture: CardGesture;
  }) => React.ReactNode;
}

function ReorderableItemWrapper<T>({
  item,
  itemKey,
  index,
  canReorder,
  isDragging,
  dragTranslateY,
  onMeasureHeight,
  onStartDrag,
  onMoveDrag,
  onEndDrag,
  onTapItem,
  renderRow,
}: ReorderableItemWrapperProps<T>) {
  const indexRef = useRef(index);
  indexRef.current = index;
  const itemRef = useRef(item);
  itemRef.current = item;
  const onTapRef = useRef(onTapItem);
  onTapRef.current = onTapItem;

  const cardGesture = useMemo<CardGesture>(() => {
    const tap = Gesture.Tap()
      .runOnJS(true)
      .maxDuration(250)
      .maxDistance(16)
      .onEnd((_e, success) => {
        if (success) {
          onTapRef.current?.(itemRef.current);
        }
      });

    if (!canReorder) {
      return tap;
    }

    // IMPORTANT on Android PanGestureHandler:
    // Setting minDistance(10000) prevents movement-based premature activation
    // so ONLY the 240ms long-press timer can activate the drag, while normal
    // scroll movement (>touchSlop before 240ms) fails Pan immediately so the
    // parent ScrollView scrolls smoothly without lag.
    const panDrag = Gesture.Pan()
      .runOnJS(true)
      .activateAfterLongPress(240)
      .minDistance(10000)
      .onStart((e) => {
        onStartDrag(itemKey, indexRef.current, e.absoluteY);
      })
      .onUpdate((e) => {
        onMoveDrag(e.absoluteY);
      })
      .onFinalize(() => {
        onEndDrag();
      });

    return Gesture.Exclusive(panDrag, tap);
  }, [canReorder, itemKey, onStartDrag, onMoveDrag, onEndDrag]);

  return (
    <Animated.View
      collapsable={false}
      onLayout={(e) => {
        const h = e.nativeEvent.layout.height;
        if (h > 0) onMeasureHeight(itemKey, h);
      }}
      style={
        isDragging
          ? {
              zIndex: 100,
              elevation: 14,
              transform: [{ translateY: dragTranslateY }, { scale: 1.025 }],
            }
          : undefined
      }
    >
      {renderRow({ item, index, isDragging, cardGesture })}
    </Animated.View>
  );
}

interface ReorderableExerciseListProps<T> {
  items: T[];
  keyExtractor: (item: T) => string;
  enabled?: boolean;
  gap?: number;
  containerStyle?: ViewStyle;
  onDragStateChange?: (isDragging: boolean) => void;
  onReorderCommit: (nextItems: T[]) => void;
  onTapItem?: (item: T) => void;
  renderRow: (params: {
    item: T;
    index: number;
    isDragging: boolean;
    cardGesture: CardGesture;
  }) => React.ReactNode;
}

/**
 * Native gesture-handler driven list supporting BOTH:
 * - Quick tap on any exercise card (opens full exercise details)
 * - Hold (~230ms) + drag up/down directly on the card to reorder smoothly at 60fps
 *   (natively cancels parent RNGH ScrollView during drag, zero jump on swap).
 */
export function ReorderableExerciseList<T>({
  items,
  keyExtractor,
  enabled = true,
  gap = 10,
  containerStyle,
  onDragStateChange,
  onReorderCommit,
  onTapItem,
  renderRow,
}: ReorderableExerciseListProps<T>) {
  const { hapticsEnabled } = useTheme();
  const [liveItems, setLiveItems] = useState<T[]>(items);
  const [draggingKey, setDraggingKey] = useState<string | null>(null);

  const liveItemsRef = useRef<T[]>(items);
  const activeKeyRef = useRef<string | null>(null);
  const activeIdxRef = useRef<number>(-1);
  const anchorYRef = useRef<number>(0);
  const changedRef = useRef<boolean>(false);
  const heightsRef = useRef<Record<string, number>>({});
  const dragTranslateY = useRef(new Animated.Value(0)).current;

  const keyExtractorRef = useRef(keyExtractor);
  keyExtractorRef.current = keyExtractor;
  const onCommitRef = useRef(onReorderCommit);
  onCommitRef.current = onReorderCommit;
  const onDragStateRef = useRef(onDragStateChange);
  onDragStateRef.current = onDragStateChange;
  const hapticsRef = useRef(hapticsEnabled);
  hapticsRef.current = hapticsEnabled;

  useEffect(() => {
    if (activeKeyRef.current !== null) return;
    liveItemsRef.current = items;
    setLiveItems(items);
  }, [items]);

  const handleMeasureHeight = useCallback((key: string, height: number) => {
    heightsRef.current[key] = height;
  }, []);

  const handleStartDrag = useCallback(
    (key: string, index: number, absoluteY: number) => {
      if (liveItemsRef.current.length < 2) return;
      if (hapticsRef.current) fitraaNative.vibrate("tap");
      activeKeyRef.current = key;
      activeIdxRef.current = index;
      anchorYRef.current = absoluteY;
      changedRef.current = false;
      dragTranslateY.setValue(0);
      setDraggingKey(key);
      onDragStateRef.current?.(true);
    },
    [dragTranslateY]
  );

  const handleMoveDrag = useCallback(
    (absoluteY: number) => {
      if (activeKeyRef.current === null) return;
      let list = liveItemsRef.current;
      let curIdx = activeIdxRef.current;
      if (curIdx < 0 || curIdx >= list.length) return;

      let dy = absoluteY - anchorYRef.current;

      // Support fast drags crossing multiple rows in one frame
      while (dy > 0 && curIdx < list.length - 1) {
        const nextKey = keyExtractorRef.current(list[curIdx + 1]);
        const stepH = (heightsRef.current[nextKey] ?? 96) + gap;
        if (dy > stepH * 0.5) {
          const nextList = [...list];
          [nextList[curIdx], nextList[curIdx + 1]] = [
            nextList[curIdx + 1],
            nextList[curIdx],
          ];
          list = nextList;
          liveItemsRef.current = nextList;
          curIdx += 1;
          activeIdxRef.current = curIdx;
          anchorYRef.current += stepH;
          dy -= stepH;
          changedRef.current = true;
          setLiveItems(nextList);
          if (hapticsRef.current) fitraaNative.vibrate("tick");
        } else {
          break;
        }
      }

      while (dy < 0 && curIdx > 0) {
        const prevKey = keyExtractorRef.current(list[curIdx - 1]);
        const stepH = (heightsRef.current[prevKey] ?? 96) + gap;
        if (dy < -stepH * 0.5) {
          const nextList = [...list];
          [nextList[curIdx], nextList[curIdx - 1]] = [
            nextList[curIdx - 1],
            nextList[curIdx],
          ];
          list = nextList;
          liveItemsRef.current = nextList;
          curIdx -= 1;
          activeIdxRef.current = curIdx;
          anchorYRef.current -= stepH;
          dy += stepH;
          changedRef.current = true;
          setLiveItems(nextList);
          if (hapticsRef.current) fitraaNative.vibrate("tick");
        } else {
          break;
        }
      }

      dragTranslateY.setValue(dy);
    },
    [gap, dragTranslateY]
  );

  const handleEndDrag = useCallback(() => {
    if (activeKeyRef.current === null) return;
    const didChange = changedRef.current;
    const finalOrder = [...liveItemsRef.current];

    activeKeyRef.current = null;
    activeIdxRef.current = -1;
    changedRef.current = false;
    dragTranslateY.setValue(0);
    setDraggingKey(null);
    onDragStateRef.current?.(false);

    if (didChange) {
      onCommitRef.current(finalOrder);
    }
  }, [dragTranslateY]);

  const canReorder = enabled && liveItems.length > 1;

  return (
    <View style={[{ gap }, containerStyle]}>
      {liveItems.map((item, idx) => {
        const key = keyExtractor(item);
        return (
          <ReorderableItemWrapper
            key={key}
            item={item}
            itemKey={key}
            index={idx}
            canReorder={canReorder}
            isDragging={draggingKey === key}
            dragTranslateY={dragTranslateY}
            onMeasureHeight={handleMeasureHeight}
            onStartDrag={handleStartDrag}
            onMoveDrag={handleMoveDrag}
            onEndDrag={handleEndDrag}
            onTapItem={onTapItem}
            renderRow={renderRow}
          />
        );
      })}
    </View>
  );
}

export { GestureDetector };
