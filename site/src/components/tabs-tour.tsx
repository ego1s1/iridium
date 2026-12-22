"use client";

import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { PhoneFrame } from "@/components/phone-frame";
import { asset } from "@/lib/asset";

const PANELS = [
  {
    value: "themes",
    label: "Themes",
    title: "Sets one of five themes per book",
    body: "Light, sepia, grey, dark and pitch black are set per book. Colorschemes, font and spacing are customisable in the reader.",
    img: "/screenshots/themes.jpg",
    alt: "Reading theme picker listing light, sepia, grey, dark and pitch black",
  },
  {
    value: "reading",
    label: "Reading",
    title: "Shows contents, theme and settings on the page",
    body: "The reader top bar carries contents, the theme picker and settings. Changes apply without leaving the page.",
    img: "/screenshots/reader.jpg",
    alt: "Reader top bar with contents, theme and settings buttons",
  },
  {
    value: "shelves",
    label: "Shelves",
    title: "Sorts and filters the library shelf",
    body: "Sort the shelf and filter it to the books you are reading. Covers come from the EPUB files.",
    img: "/screenshots/sort.jpg",
    alt: "Library sort, filter and display options",
  },
];

export function TabsTour() {
  return (
    <Tabs defaultValue="themes" className="flex min-h-0 flex-1 flex-col">
      <TabsList className="mb-8 self-start">
        {PANELS.map((panel) => (
          <TabsTrigger key={panel.value} value={panel.value} className="h-11 min-h-[44px] px-5">
            {panel.label}
          </TabsTrigger>
        ))}
      </TabsList>
      {PANELS.map((panel) => (
        <TabsContent
          key={panel.value}
          value={panel.value}
          className="grid min-h-0 flex-1 items-center gap-12 md:grid-cols-12"
        >
          <div className="md:col-span-5">
            <h3 className="font-heading text-[24px] leading-tight font-normal md:text-[28px]">{panel.title}</h3>
            <p className="mt-4 max-w-[52ch] text-base leading-relaxed text-foreground/80">
              {panel.body}
            </p>
          </div>
          <div className="flex justify-start md:col-span-6 md:col-start-7 md:justify-center">
            <PhoneFrame src={asset(panel.img)} alt={panel.alt} className="h-[420px] md:h-[500px]" />
          </div>
        </TabsContent>
      ))}
    </Tabs>
  );
}
