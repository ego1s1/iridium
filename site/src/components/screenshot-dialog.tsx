"use client";

import type { ReactNode } from "react";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogTitle,
  DialogTrigger,
} from "@/components/ui/dialog";

export function ScreenshotDialog({
  title,
  description,
  imageSrc,
  children,
}: {
  title: string;
  description: string;
  imageSrc: string;
  children: ReactNode;
}) {
  return (
    <Dialog>
      <DialogTrigger
        className="m-zoom m-lift block w-full cursor-pointer overflow-hidden rounded-[2rem] text-left focus-visible:ring-2 focus-visible:ring-ring"
        aria-label={`Open larger view: ${title}`}
      >
        {children}
      </DialogTrigger>
      <DialogContent className="max-h-[92svh] w-auto max-w-[92vw] overflow-hidden p-2 sm:max-w-md">
        <DialogTitle className="sr-only">{title}</DialogTitle>
        <DialogDescription className="sr-only">{description}</DialogDescription>
        <img
          src={imageSrc}
          alt={title}
          className="max-h-[86svh] w-auto rounded-xl object-contain"
        />
      </DialogContent>
    </Dialog>
  );
}
