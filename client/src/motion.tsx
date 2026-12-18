import { useLayoutEffect, useRef, useState, type ReactNode } from "react";

const exitDuration = 160;

export function useExitValue<T>(value: T | null): T | null {
  const retained = useRef(value);
  const [, setRender] = useState(0);
  useLayoutEffect(() => {
    if (value !== null) {
      retained.current = value;
      return;
    }
    if (retained.current === null) return;
    const remove = () => {
      retained.current = null;
      setRender((frame) => frame + 1);
    };
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
      remove();
      return;
    }
    const timer = window.setTimeout(remove, exitDuration);
    return () => window.clearTimeout(timer);
  }, [value]);
  return value ?? retained.current;
}

export function Disclosure({ open, children, id }: { open: boolean; children: ReactNode; id?: string }) {
  const shown = useExitValue(open ? true : null);
  return (
    <div className="disclosure" id={id} data-open={open || undefined} inert={!open}>
      <div className="disclosure-content">{shown && children}</div>
    </div>
  );
}

export function MotionDialog<T>({ value, className, label, onClose, children }: {
  value: T | null;
  className: string;
  label?: string;
  onClose: () => void;
  children: (value: T) => ReactNode;
}) {
  const ref = useRef<HTMLDialogElement>(null);
  const shown = useExitValue(value);
  const visible = shown !== null;
  const open = value !== null;
  useLayoutEffect(() => {
    const dialog = ref.current;
    if (!dialog) return;
    if (visible && !dialog.open) {
      dialog.showModal();
      dialog.querySelector<HTMLElement>("[data-initial-focus]")?.focus({ preventScroll: true });
    }
    if (!visible && dialog.open) dialog.close();
  }, [visible]);
  return (
    <dialog
      ref={ref}
      className={className}
      aria-label={label}
      data-closing={visible && !open ? "" : undefined}
      onCancel={(event) => { event.preventDefault(); if (open) onClose(); }}
      onClick={(event) => {
        if (!open || event.target !== event.currentTarget) return;
        const { left, right, top, bottom } = event.currentTarget.getBoundingClientRect();
        if (event.clientX < left || event.clientX > right || event.clientY < top || event.clientY > bottom) onClose();
      }}
    >
      {shown !== null && <div inert={!open}>{children(shown)}</div>}
    </dialog>
  );
}
