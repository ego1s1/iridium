"use client";

import { useState } from "react";
import { Menu, X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { RELEASES_URL } from "@/lib/asset";

const LINKS = [
  { label: "Screens", href: "#screens" },
  { label: "Reader", href: "#reader" },
  { label: "Storage", href: "#storage" },
  { label: "Questions", href: "#questions" },
];

export function SiteHeader() {
  const [open, setOpen] = useState(false);

  return (
    <header className="fixed inset-x-0 top-0 z-10 border-b border-border bg-background">
      <div className="wrap flex h-[72px] items-center justify-between gap-4">
        <a
          href="#top"
          className="sr-only focus:not-sr-only focus:absolute focus:top-2 focus:left-2 focus:z-20 focus:rounded-md focus:bg-primary focus:px-4 focus:py-2 focus:text-primary-foreground"
        >
          Skip to content
        </a>
        <a href="#top" className="flex min-h-[44px] items-center gap-3" aria-label="Iridium home">
          <span className="grid size-8 grid-cols-2 gap-1" aria-hidden="true">
            <span className="rounded-[4px] bg-primary" />
            <span className="rounded-[4px] bg-foreground/70" />
            <span className="rounded-[4px] bg-foreground/70" />
            <span className="rounded-[4px] bg-primary/60" />
          </span>
          <span className="font-heading text-[20px] font-medium tracking-tight">Iridium</span>
        </a>

        <nav className="hidden items-center gap-8 md:flex" aria-label="Sections">
          {LINKS.map((link) => (
            <a
              key={link.href}
              href={link.href}
              className="text-[15px] font-medium text-foreground/80 underline-offset-4 hover:text-foreground hover:underline"
            >
              {link.label}
            </a>
          ))}
        </nav>

        <div className="flex items-center gap-2">
          <Button
            render={<a href={RELEASES_URL} />}
            className="m-press h-11 px-5 text-base max-md:hidden"
          >
            Download the APK
          </Button>
          <Button
            type="button"
            variant="outline"
            size="icon-lg"
            className="size-11 md:hidden"
            aria-expanded={open}
            aria-label={open ? "Close menu" : "Open menu"}
            onClick={() => setOpen((v) => !v)}
          >
            {open ? <X /> : <Menu />}
          </Button>
        </div>
      </div>

      {open && (
        <nav className="border-t border-border md:hidden" aria-label="Sections">
          <div className="wrap flex flex-col py-2">
            {LINKS.map((link) => (
              <a
                key={link.href}
                href={link.href}
                onClick={() => setOpen(false)}
                className="flex h-14 items-center text-base font-medium"
              >
                {link.label}
              </a>
            ))}
            <Button
              render={<a href={RELEASES_URL} />}
              className="m-press my-3 h-12 text-base"
            >
              Download the APK
            </Button>
          </div>
        </nav>
      )}
    </header>
  );
}
