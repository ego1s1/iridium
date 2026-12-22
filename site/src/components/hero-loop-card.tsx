"use client";

import { useState } from "react";
import { Pause, Play, Search } from "lucide-react";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { cn } from "@/lib/utils";

const STEPS = [
  { className: "loop-step-1", text: "Search inside the books" },
  { className: "loop-step-2", text: "The sentence around the match" },
  { className: "loop-step-3", text: "Tap to open that chapter" },
];

export function HeroLoopCard() {
  const [paused, setPaused] = useState(false);

  return (
    <Card className={cn("relative w-[240px] bg-card/95 sm:w-[280px]", paused && "loop-paused")}>
      <CardHeader className="pb-2">
        <CardTitle className="flex items-center gap-2 text-base">
          <Search className="size-4 text-primary" aria-hidden="true" />
          Full-text search
        </CardTitle>
      </CardHeader>
      <CardContent className="space-y-2 pb-5">
        {STEPS.map((step) => (
          <p key={step.text} className={cn("text-sm leading-snug", step.className)}>
            {step.text}
          </p>
        ))}
        <button
          type="button"
          onClick={() => setPaused((v) => !v)}
          aria-label={paused ? "Play animation" : "Pause animation"}
          aria-pressed={paused}
          className="absolute right-3 bottom-3 grid size-8 cursor-pointer place-items-center rounded-full bg-primary text-primary-foreground focus-visible:ring-2 focus-visible:ring-ring"
        >
          {paused ? <Play className="size-4" /> : <Pause className="size-4" />}
        </button>
      </CardContent>
    </Card>
  );
}
