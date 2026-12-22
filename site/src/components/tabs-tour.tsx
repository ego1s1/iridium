"use client";

import {
  AlignLeft,
  BookOpen,
  CornerDownRight,
  LayoutGrid,
  Navigation,
  Paintbrush,
  Palette,
  Search,
  Type,
} from "lucide-react";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { PhoneFrame } from "@/components/phone-frame";
import { asset } from "@/lib/asset";

const PANELS = [
  {
    value: "themes",
    label: "Themes",
    title: "Sets one of five themes per book",
    body: "Light, sepia, grey, dark and pitch black, chosen per book and kept for it.",
    mechanisms: [
      { Icon: Palette, title: "Five palettes", detail: "Light through pitch black." },
      { Icon: BookOpen, title: "Per book", detail: "Each title remembers its own." },
      { Icon: Type, title: "Type and spacing", detail: "Font, size and leading." },
    ],
    img: "/screenshots/themes.jpg",
    alt: "Reading theme picker listing light, sepia, grey, dark and pitch black",
  },
  {
    value: "search",
    label: "Search",
    title: "Searches the text inside your books",
    body: "Chapter text is indexed on your device, and each result shows the sentence around the match.",
    mechanisms: [
      { Icon: Search, title: "On device", detail: "The index is built on your phone." },
      { Icon: AlignLeft, title: "Sentence context", detail: "Every hit shows its line." },
      {
        Icon: CornerDownRight,
        title: "Open the match",
        detail: "Tap a result to open the chapter.",
      },
    ],
    img: "/screenshots/search.jpg",
    alt: "Full-text search results showing the sentence around each match",
  },
  {
    value: "interface",
    label: "Interface",
    title: "Adapts colour, navigation and layout",
    body: "Built with Jetpack Compose and Material 3 Expressive, for phones and tablets.",
    mechanisms: [
      { Icon: Paintbrush, title: "Wallpaper colour", detail: "Your wallpaper sets the palette." },
      { Icon: Navigation, title: "Floating pill", detail: "Navigation sits in one pill." },
      { Icon: LayoutGrid, title: "Phone to tablet", detail: "Layouts adapt to the screen." },
    ],
    img: "/screenshots/library.jpg",
    alt: "Iridium library with book covers and floating navigation pill",
  },
];

export function TabsTour() {
  return (
    <Tabs defaultValue="themes" className="flex min-h-0 flex-1 flex-col">
      <TabsList className="mb-6 flex self-start gap-1 bg-transparent p-0 md:mb-8">
        {PANELS.map((panel) => (
          <TabsTrigger
            key={panel.value}
            value={panel.value}
            className="m-press h-11 min-h-[44px] flex-none rounded-full px-4 text-sm text-muted-foreground data-active:bg-primary data-active:text-primary-foreground"
          >
            {panel.label}
          </TabsTrigger>
        ))}
      </TabsList>
      {PANELS.map((panel, index) => (
        <TabsContent
          key={panel.value}
          value={panel.value}
          className="flex min-h-0 flex-col gap-8 md:grid md:grid-cols-12 md:items-start md:gap-6"
        >
          <div className="flex flex-col md:col-span-5 md:justify-center">
            <h3 className="font-heading text-[30px] leading-[1.08] md:text-[40px]">
              {panel.title}
            </h3>
            <p className="mt-4 max-w-[52ch] text-base leading-relaxed text-foreground/80">
              {panel.body}
            </p>
            <ul className="mt-6 hidden divide-y divide-border border-y border-border md:mt-8 md:grid">
              {panel.mechanisms.map(({ Icon, title, detail }) => (
                <li key={title} className="flex items-start gap-4 py-4">
                  <span className="mt-1 grid size-10 shrink-0 place-items-center rounded-xl bg-primary/10 text-primary ring-1 ring-primary/20">
                    <Icon className="size-4" aria-hidden="true" />
                  </span>
                  <span className="min-w-0">
                    <span className="block text-sm font-medium text-foreground">{title}</span>
                    <span className="mt-1 block text-sm leading-relaxed text-foreground/70">
                      {detail}
                    </span>
                  </span>
                </li>
              ))}
            </ul>
          </div>
          <div className="relative flex min-h-[300px] items-center justify-center overflow-hidden rounded-3xl border border-border bg-card/40 p-4 md:min-h-[420px] md:flex-1 md:col-span-6 md:col-start-7 md:p-6">
            <div aria-hidden="true" className="ground-ruled absolute inset-0 opacity-70" />
            <div
              aria-hidden="true"
              className="absolute inset-0 bg-[radial-gradient(60%_55%_at_50%_38%,rgba(201,168,118,0.16),transparent_70%)]"
            />
            <span aria-hidden="true" className="absolute top-4 left-6 h-px w-8 bg-primary/60" />
            <span
              aria-hidden="true"
              className="absolute top-4 right-6 font-mono text-[10px] tracking-[0.2em] text-muted-foreground"
            >
              0{index + 1}
            </span>
            <PhoneFrame
              src={asset(panel.img)}
              alt={panel.alt}
              className="relative w-[170px] max-w-full md:w-[205px]"
            />
          </div>
        </TabsContent>
      ))}
    </Tabs>
  );
}
