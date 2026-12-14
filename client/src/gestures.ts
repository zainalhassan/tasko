import { useCallback, useEffect, useRef, useState, type CSSProperties, type PointerEvent as ReactPointerEvent, type RefObject } from "react";

export function pulse(ms = 8) {
  try {
    navigator.vibrate?.(ms);
  } catch {
    /* haptics are optional */
  }
}

type StageOptions = {
  /** Horizontal flick: +1 for a swipe toward the left (next), -1 toward the right. */
  flick?: (shift: 1 | -1) => void;
  /** Vertical pull: down opens the month, up closes it. */
  pull?: {
    monthOpen: boolean;
    onOpen: () => void;
    onClose: () => void;
    /** When set, pulling down only counts while this scroller sits at its top. */
    scroller?: () => HTMLElement | null;
  };
};

const EDGE = 36;
const DISTANCE = 56;

/** Touch flick (day ± 1, Tasks ↔ Habits) and calendar pull, ported from Android Gestures.kt. */
export function useStage(ref: RefObject<HTMLElement | null>, options: StageOptions, enabled = true) {
  const latest = useRef(options);
  latest.current = options;
  useEffect(() => {
    const element = ref.current;
    if (!element || !enabled) return;
    let track: {
      x: number;
      y: number;
      t: number;
      mode: "pending" | "h" | "v" | "none";
      flickOk: boolean;
      atTop: boolean;
      dx: number;
      dy: number;
    } | null = null;

    const start = (event: TouchEvent) => {
      if (event.touches.length !== 1) {
        track = null;
        return;
      }
      const touch = event.touches[0];
      const rect = element.getBoundingClientRect();
      const target = event.target as Element | null;
      const scroller = latest.current.pull?.scroller?.();
      track = {
        x: touch.clientX,
        y: touch.clientY,
        t: performance.now(),
        mode: "pending",
        flickOk: touch.clientX - rect.left > EDGE && rect.right - touch.clientX > EDGE && !target?.closest("[data-noflick]"),
        atTop: !scroller || scroller.scrollTop <= 0,
        dx: 0,
        dy: 0,
      };
    };
    const move = (event: TouchEvent) => {
      if (!track || event.touches.length !== 1) return;
      const touch = event.touches[0];
      track.dx = touch.clientX - track.x;
      track.dy = touch.clientY - track.y;
      if (track.mode === "pending") {
        if (Math.abs(track.dx) > 8 && Math.abs(track.dx) > Math.abs(track.dy)) track.mode = track.flickOk && latest.current.flick ? "h" : "none";
        else if (Math.abs(track.dy) > 8 && Math.abs(track.dy) > Math.abs(track.dx)) track.mode = latest.current.pull ? "v" : "none";
      }
    };
    const end = () => {
      const current = track;
      track = null;
      if (!current) return;
      const elapsed = Math.max(1, performance.now() - current.t);
      if (current.mode === "h") {
        const speed = Math.abs(current.dx) / elapsed;
        if (Math.abs(current.dx) >= DISTANCE || (speed > 0.9 && Math.abs(current.dx) > 16)) {
          pulse();
          latest.current.flick?.(current.dx < 0 ? 1 : -1);
        }
      } else if (current.mode === "v") {
        const pull = latest.current.pull;
        if (!pull) return;
        const speed = Math.abs(current.dy) / elapsed;
        const far = Math.abs(current.dy) >= DISTANCE || (speed > 0.9 && Math.abs(current.dy) > 16);
        if (!far) return;
        if (current.dy > 0 && !pull.monthOpen && current.atTop) {
          pulse();
          pull.onOpen();
        } else if (current.dy < 0 && pull.monthOpen) {
          const scroller = pull.scroller?.();
          const exhausted = !scroller || scroller.scrollTop + scroller.clientHeight >= scroller.scrollHeight - 2;
          if (exhausted) {
            pulse();
            pull.onClose();
          }
        }
      }
    };
    const cancel = () => {
      track = null;
    };
    element.addEventListener("touchstart", start, { passive: true });
    element.addEventListener("touchmove", move, { passive: true });
    element.addEventListener("touchend", end, { passive: true });
    element.addEventListener("touchcancel", cancel, { passive: true });
    return () => {
      element.removeEventListener("touchstart", start);
      element.removeEventListener("touchmove", move);
      element.removeEventListener("touchend", end);
      element.removeEventListener("touchcancel", cancel);
    };
  }, [ref, enabled]);
}

/** Back-swipe from the left edge on sub-pages. */
export function useEdgeBack(ref: RefObject<HTMLElement | null>, onBack: () => void, enabled = true) {
  const latest = useRef(onBack);
  latest.current = onBack;
  useEffect(() => {
    const element = ref.current;
    if (!element || !enabled) return;
    let track: { x: number; y: number; locked: boolean; dead: boolean } | null = null;
    const start = (event: TouchEvent) => {
      const touch = event.touches[0];
      const rect = element.getBoundingClientRect();
      track = { x: touch.clientX, y: touch.clientY, locked: false, dead: touch.clientX - rect.left > 32 };
    };
    const move = (event: TouchEvent) => {
      if (!track || track.dead) return;
      const touch = event.touches[0];
      const dx = touch.clientX - track.x;
      const dy = touch.clientY - track.y;
      if (!track.locked) {
        if (Math.abs(dy) > 8 && Math.abs(dy) > dx) track.dead = true;
        else if (dx > 8) track.locked = true;
      }
    };
    const end = (event: TouchEvent) => {
      const current = track;
      track = null;
      if (!current || current.dead || !current.locked) return;
      const touch = event.changedTouches[0];
      if (touch.clientX - current.x > 72) {
        pulse();
        latest.current();
      }
    };
    element.addEventListener("touchstart", start, { passive: true });
    element.addEventListener("touchmove", move, { passive: true });
    element.addEventListener("touchend", end, { passive: true });
    return () => {
      element.removeEventListener("touchstart", start);
      element.removeEventListener("touchmove", move);
      element.removeEventListener("touchend", end);
    };
  }, [ref, enabled]);
}

export type Reorder = {
  rootRef: RefObject<HTMLElement | null>;
  draggingId: string | null;
  begin: (id: string, y: number) => boolean;
  move: (y: number) => void;
  end: (commit: boolean) => void;
  styleOf: (id: string, index: number) => CSSProperties | undefined;
};

/** Long-press reorder for a list whose direct children carry `data-rid` in the same order as `ids`. */
export function useReorder(ids: string[], onCommit: (ids: string[]) => void): Reorder {
  const rootRef = useRef<HTMLElement | null>(null);
  const [drag, setDrag] = useState<{ id: string; from: number; to: number; dy: number } | null>(null);
  const info = useRef<{ rects: Array<{ top: number; height: number }>; startY: number; gap: number } | null>(null);
  const idsRef = useRef(ids);
  idsRef.current = ids;
  const commitRef = useRef(onCommit);
  commitRef.current = onCommit;
  const dragRef = useRef(drag);
  dragRef.current = drag;

  const dragging = drag !== null;
  useEffect(() => {
    if (!dragging) return;
    const block = (event: TouchEvent) => {
      if (event.cancelable) event.preventDefault();
    };
    window.addEventListener("touchmove", block, { passive: false });
    return () => window.removeEventListener("touchmove", block);
  }, [dragging]);

  const begin = useCallback((id: string, y: number) => {
    const root = rootRef.current;
    if (!root) return false;
    const nodes = Array.from(root.children).filter((node): node is HTMLElement => node instanceof HTMLElement && node.dataset.rid !== undefined);
    const list = idsRef.current;
    if (nodes.length !== list.length || list.length < 2) return false;
    const from = list.indexOf(id);
    if (from < 0) return false;
    const rects = nodes.map((node) => {
      const box = node.getBoundingClientRect();
      return { top: box.top, height: box.height };
    });
    const gap = rects.length > 1 ? Math.max(0, rects[1].top - (rects[0].top + rects[0].height)) : 0;
    info.current = { rects, startY: y, gap };
    setDrag({ id, from, to: from, dy: 0 });
    pulse(14);
    return true;
  }, []);

  const move = useCallback((y: number) => {
    const state = info.current;
    if (!state) return;
    setDrag((current) => {
      if (!current) return current;
      const dy = y - state.startY;
      const box = state.rects[current.from];
      const center = box.top + box.height / 2 + dy;
      let to = current.from;
      if (center < state.rects[0].top) to = 0;
      else if (center >= state.rects[state.rects.length - 1].top) to = state.rects.length - 1;
      else {
        for (let index = 0; index < state.rects.length; index++) {
          const rect = state.rects[index];
          if (center >= rect.top && center < rect.top + rect.height + state.gap) {
            to = index;
            break;
          }
        }
      }
      return { ...current, to, dy };
    });
  }, []);

  const end = useCallback((commit: boolean) => {
    const current = dragRef.current;
    info.current = null;
    setDrag(null);
    if (!current || !commit || current.from === current.to) return;
    const next = idsRef.current.slice();
    const [item] = next.splice(current.from, 1);
    next.splice(current.to, 0, item);
    commitRef.current(next);
  }, []);

  const styleOf = useCallback(
    (id: string, index: number): CSSProperties | undefined => {
      if (!drag || !info.current) return undefined;
      if (id === drag.id) return { transform: `translateY(${drag.dy}px)` };
      const height = info.current.rects[drag.from].height + info.current.gap;
      if (index > drag.from && index <= drag.to) return { transform: `translateY(${-height}px)` };
      if (index < drag.from && index >= drag.to) return { transform: `translateY(${height}px)` };
      return undefined;
    },
    [drag],
  );

  return { rootRef, draggingId: drag?.id ?? null, begin, move, end, styleOf };
}

type RowOptions = {
  id: string;
  /** Swipe right. Undefined disables it. */
  onStart?: () => void;
  /** Swipe left. Undefined disables it. */
  onEnd?: () => void;
  reorder?: Reorder | null;
};

const TRIGGER = 88;

/** Swipe-to-act plus long-press reorder on a row. Pointer based so it works with touch and mouse. */
export function useRowGesture(options: RowOptions) {
  const latest = useRef(options);
  latest.current = options;
  const [offset, setOffset] = useState(0);
  const [settling, setSettling] = useState(false);
  const track = useRef<{
    pointer: number;
    x: number;
    y: number;
    mode: "pending" | "swipe" | "drag" | "dead";
    timer: number | null;
    node: HTMLElement;
  } | null>(null);
  const swallow = useRef(false);

  const clear = useCallback(() => {
    const current = track.current;
    if (current?.timer != null) window.clearTimeout(current.timer);
    track.current = null;
  }, []);

  useEffect(() => clear, [clear]);

  const onPointerDown = useCallback((event: ReactPointerEvent<HTMLElement>) => {
    if (event.button !== 0 || !event.isPrimary) return;
    const node = event.currentTarget;
    const current = latest.current;
    clear();
    setSettling(false);
    const entry = {
      pointer: event.pointerId,
      x: event.clientX,
      y: event.clientY,
      mode: "pending" as const,
      timer: null as number | null,
      node,
    };
    track.current = entry;
    if (current.reorder) {
      entry.timer = window.setTimeout(() => {
        const now = track.current;
        if (!now || now.mode !== "pending") return;
        const reorder = latest.current.reorder;
        if (reorder?.begin(latest.current.id, now.y)) {
          now.mode = "drag";
          try {
            now.node.setPointerCapture(now.pointer);
          } catch {
            /* capture is best effort */
          }
        }
      }, 380);
    }
  }, [clear]);

  const onPointerMove = useCallback((event: ReactPointerEvent<HTMLElement>) => {
    const current = track.current;
    if (!current || event.pointerId !== current.pointer) return;
    const dx = event.clientX - current.x;
    const dy = event.clientY - current.y;
    if (current.mode === "pending") {
      const across = Math.abs(dx) > 10 && Math.abs(dx) > Math.abs(dy);
      const down = Math.abs(dy) > 10 && Math.abs(dy) > Math.abs(dx);
      const wants = latest.current.onStart || latest.current.onEnd;
      if (across && wants) {
        if (current.timer != null) window.clearTimeout(current.timer);
        current.timer = null;
        current.mode = "swipe";
        try {
          current.node.setPointerCapture(current.pointer);
        } catch {
          /* capture is best effort */
        }
      } else if (across || down) {
        if (current.timer != null) window.clearTimeout(current.timer);
        current.timer = null;
        current.mode = "dead";
      }
    }
    if (current.mode === "swipe") {
      const allowed = dx > 0 ? Boolean(latest.current.onStart) : Boolean(latest.current.onEnd);
      const raw = allowed ? dx : dx * 0.15;
      setOffset(Math.max(-150, Math.min(150, raw)));
    } else if (current.mode === "drag") {
      latest.current.reorder?.move(event.clientY);
    }
  }, []);

  const finish = useCallback((event: ReactPointerEvent<HTMLElement>, commit: boolean) => {
    const current = track.current;
    if (!current || event.pointerId !== current.pointer) return;
    const mode = current.mode;
    clear();
    try {
      current.node.releasePointerCapture(current.pointer);
    } catch {
      /* already released */
    }
    if (mode === "swipe") {
      swallow.current = true;
      window.setTimeout(() => {
        swallow.current = false;
      }, 60);
      const dx = event.clientX - current.x;
      setSettling(true);
      setOffset(0);
      if (commit) {
        if (dx >= TRIGGER && latest.current.onStart) {
          pulse(12);
          latest.current.onStart();
        } else if (dx <= -TRIGGER && latest.current.onEnd) {
          pulse(8);
          latest.current.onEnd();
        }
      }
    } else if (mode === "drag") {
      swallow.current = true;
      window.setTimeout(() => {
        swallow.current = false;
      }, 60);
      latest.current.reorder?.end(commit);
    }
  }, [clear]);

  return {
    offset,
    settling,
    bind: {
      onPointerDown,
      onPointerMove,
      onPointerUp: (event: ReactPointerEvent<HTMLElement>) => finish(event, true),
      onPointerCancel: (event: ReactPointerEvent<HTMLElement>) => finish(event, false),
      onClickCapture: (event: { preventDefault: () => void; stopPropagation: () => void }) => {
        if (!swallow.current) return;
        event.preventDefault();
        event.stopPropagation();
      },
      onContextMenu: (event: { preventDefault: () => void }) => {
        if (latest.current.reorder) event.preventDefault();
      },
    },
  };
}
