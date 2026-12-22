"use client";

import { useEffect, useRef, useState } from "react";
import { cn } from "@/lib/utils";

export function WordHighlight({ text, strong }: { text: string; strong: string }) {
  const ref = useRef<HTMLParagraphElement>(null);
  const [progress, setProgress] = useState(0);
  const words = text.split(" ");

  useEffect(() => {
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
      const id = requestAnimationFrame(() => setProgress(1));
      return () => cancelAnimationFrame(id);
    }
    let frame = 0;
    const update = () => {
      frame = 0;
      const el = ref.current;
      if (!el) return;
      const rect = el.getBoundingClientRect();
      const vh = window.innerHeight;
      const p = (vh * 0.72 - rect.top) / Math.max(rect.height, 1);
      setProgress(Math.min(1, Math.max(0, p)));
    };
    const onScroll = () => {
      if (!frame) frame = requestAnimationFrame(update);
    };
    update();
    window.addEventListener("scroll", onScroll, { passive: true });
    window.addEventListener("resize", onScroll);
    return () => {
      window.removeEventListener("scroll", onScroll);
      window.removeEventListener("resize", onScroll);
      if (frame) cancelAnimationFrame(frame);
    };
  }, []);

  const lit = Math.round(progress * words.length);

  return (
    <p
      ref={ref}
      className="max-w-[62ch] font-heading text-[26px] leading-[1.25] font-normal md:text-[40px]"
    >
      {words.map((word, i) => {
        const clean = word.replace(/[^A-Za-z ]/g, "");
        const isStrong = clean.toLowerCase() === strong.toLowerCase();
        return (
          <span
            key={i}
            className={cn(
              "transition-colors duration-200",
              i < lit
                ? isStrong
                  ? "text-primary"
                  : "text-foreground"
                : "text-foreground/60",
            )}
          >
            {word}{" "}
          </span>
        );
      })}
    </p>
  );
}
