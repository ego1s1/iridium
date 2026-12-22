import { PhoneFrame } from "@/components/phone-frame";
import { ScreenshotDialog } from "@/components/screenshot-dialog";
import { asset } from "@/lib/asset";
import { Reveal } from "@/components/reveal";

const SCREENS = [
  {
    title: "Library with book covers",
    description: "Iridium library with book covers",
    img: "/screenshots/library.jpg",
  },
  {
    title: "Reader page in sepia with large serif text",
    description: "Sepia reading page with large serif text",
    img: "/screenshots/sepia.jpg",
  },
  {
    title: "Full-text search results showing the sentence around each match",
    description: "Full-text search results in the library",
    img: "/screenshots/search.jpg",
  },
];

export function ScreensSection() {
  return (
    <section id="screens" className="screen" style={{ "--h": 1, "--hm": 1 } as React.CSSProperties}>
      <div className="wrap">
        <Reveal className="flex flex-col gap-4 xl:flex-row xl:items-end xl:justify-between xl:gap-12">
          <h2 className="font-heading text-[28px] leading-tight md:text-[48px] xl:shrink-0">
            Library, reader and search screens
          </h2>
          <p className="max-w-[52ch] text-base leading-relaxed text-foreground/80 xl:max-w-[38ch] xl:pb-1 xl:text-right">
            The main screen, the reading screen and full-text search, captured from the app.
          </p>
        </Reveal>
        <div className="ground-ruled mt-8 flex min-h-0 min-w-0 flex-1  items-stretch justify-between gap-4 overflow-x-auto overscroll-x-contain bg-clip-content py-1 [container-type:size] [scrollbar-width:none] md:gap-6 [&::-webkit-scrollbar]:hidden">
          {SCREENS.map((screen, index) => (
            <Reveal key={screen.img} delay={index * 90} className="shrink-0">
            <ScreenshotDialog
              key={screen.img}
              title={screen.title}
              description={screen.description}
              imageSrc={asset(screen.img)}
            >
              <PhoneFrame
                src={asset(screen.img)}
                alt={screen.description}
                className="h-[100cqh] w-[calc(100cqh*1080/2424)]"
              />
            </ScreenshotDialog>
            </Reveal>
          ))}
        </div>
      </div>
    </section>
  );
}
