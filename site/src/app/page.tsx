import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Separator } from "@/components/ui/separator";
import {
  Accordion,
  AccordionContent,
  AccordionItem,
  AccordionTrigger,
} from "@/components/ui/accordion";
import { SiteHeader } from "@/components/site-header";
import { PhoneFrame } from "@/components/phone-frame";
import { ScreenshotDialog } from "@/components/screenshot-dialog";
import { HeroLoopCard } from "@/components/hero-loop-card";
import { WordHighlight } from "@/components/word-highlight";
import { TabsTour } from "@/components/tabs-tour";
import { asset, RELEASES_URL, REPO_URL } from "@/lib/asset";
import { Bookmark, BookOpen, FolderOpen, Layers, WifiOff } from "lucide-react";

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

const FACTS = [
  {
    title: "Never copies a book",
    body: "Removing a book unlinks it. The original file stays where it was.",
    Icon: FolderOpen,
  },
  {
    title: "Works without a network",
    body: "Progress, highlights, bookmarks and preferences live on your device and work offline.",
    Icon: WifiOff,
  },
  {
    title: "Indexes on demand",
    body: "Metadata, covers and the table of contents are indexed in bounded passes, so a large book uses the same memory as a small one.",
    Icon: Layers,
  },
];

const QUESTIONS = [
  {
    value: "copy",
    q: "Does Iridium copy my books?",
    a: "No. It links folders you choose through Android Storage Access Framework and reads EPUB files in place.",
  },
  {
    value: "network",
    q: "Does it need an account or a network?",
    a: "No account is needed. Iridium works offline, and your reading data stays on your device.",
  },
  {
    value: "android",
    q: "Which Android versions does it run on?",
    a: "Android 7.0 or newer. The app is at version 0.1.0 alpha, so expect bugs.",
  },
  {
    value: "themes",
    q: "Which reading themes does it offer?",
    a: "Light, sepia, grey, dark and pitch black, set per book.",
  },
];

export default function Home() {
  return (
    <>
      <SiteHeader />
      <main id="top">
        {/* Hero: collage. Text left, sepia reader window in a lit frame right. */}
        <section className="screen" style={{ "--h": 1, "--hm": 1 } as React.CSSProperties}>
          <div className="wrap">
            <div className="grid flex-1 gap-10 md:grid-cols-12 md:gap-6" data-enter>
              <div className="flex flex-col justify-start md:col-span-5">
                <Badge variant="secondary" className="self-start text-[13px]">
                  Version 0.1.0 alpha
                </Badge>
                <h1 className="mt-6 font-heading text-[36px] leading-[1.05] font-normal tracking-tight md:text-[64px]">
                  EPUB reader for Android phones
                </h1>
                <p className="mt-5 max-w-[52ch] text-base leading-relaxed text-foreground/85 md:text-[20px]">
                  Point Iridium at a folder on your device. It reads your EPUB files where they
                  sit, and keeps your books and reading data on the device.
                </p>
                <div className="mt-8 flex flex-wrap gap-3">
                  <Button
                    render={<a href={RELEASES_URL} />}
                    className="m-press h-12 px-6 text-base"
                  >
                    Download the APK
                  </Button>
                  <Button
                    render={<a href="#screens" />}
                    variant="outline"
                    className="m-press h-12 px-6 text-base"
                  >
                    See screenshots
                  </Button>
                </div>
                <p className="mt-6 text-sm text-muted-foreground">
                  Runs on Android 7.0 or newer. No account is needed.
                </p>
              </div>

              <div className="relative h-[230px] overflow-hidden rounded-[20px] bg-[#241b14] ring-1 ring-foreground/10 md:col-span-6 md:col-start-7 md:h-auto">
                <div className="absolute top-[6%] left-[8%] h-[94%] w-[96%] overflow-hidden rounded-t-xl ring-1 ring-foreground/20">
                  <img
                    src={asset("/screenshots/sepia.jpg")}
                    alt="Reader page in sepia with large serif text"
                    className="h-full w-full object-cover object-top"
                  />
                </div>
                <div className="absolute bottom-5 left-[10%]">
                  <HeroLoopCard />
                </div>
              </div>
            </div>
          </div>
        </section>

        {/* Screens: the app-frame trio. */}
        <section
          id="screens"
          className="screen"
          style={{ "--h": 1, "--hm": 1 } as React.CSSProperties}
        >
          <div className="wrap">
            <h2 className="font-heading text-[32px] leading-tight font-normal md:text-[48px]">
              Library, reader and search screens
            </h2>
            <p className="mt-4 max-w-[62ch] text-base leading-relaxed text-foreground/80">
              The main screen, the reading screen and full-text search, captured from the app.
            </p>
            <div className="mt-10 grid flex-1 grid-cols-3 items-start gap-3 md:gap-6">
              {SCREENS.map((screen) => (
                <ScreenshotDialog
                  key={screen.img}
                  title={screen.title}
                  description={screen.description}
                  imageSrc={asset(screen.img)}
                >
                  <PhoneFrame
                    src={asset(screen.img)}
                    alt={screen.description}
                    className="mx-auto h-[500px] max-md:h-auto"
                  />
                </ScreenshotDialog>
              ))}
            </div>
          </div>
        </section>

        {/* Statement moment: storage in one claim, then three fact cards. */}
        <section className="screen" style={{ "--h": 1, "--hm": 2 } as React.CSSProperties}>
          <div className="wrap">
            <h2 className="font-heading text-[32px] leading-tight font-normal md:text-[48px]">
              EPUB storage in your own folders
            </h2>
            <div className="mt-10">
              <WordHighlight
                strong="in-place"
                text="Iridium links the folders you choose and reads each EPUB in-place. It stores covers, progress, highlights and bookmarks on your device."
              />
            </div>
            <div className="mt-12 grid gap-6 md:grid-cols-3">
              {FACTS.map((fact) => (
                <Card key={fact.title} className="m-lift min-h-[190px]">
                  <CardHeader>
                    <span className="mb-3 grid size-11 place-items-center rounded-xl bg-primary/15 text-primary">
                      <fact.Icon className="size-5" aria-hidden="true" />
                    </span>
                    <CardTitle className="text-lg">{fact.title}</CardTitle>
                  </CardHeader>
                  <CardContent>
                    <p className="text-base leading-relaxed text-foreground/80">{fact.body}</p>
                  </CardContent>
                </Card>
              ))}
            </div>
          </div>
        </section>

        {/* Reader tour: shadcn tabs with the remaining screens. */}
        <section
          id="reader"
          className="screen"
          style={{ "--h": 1, "--hm": 2 } as React.CSSProperties}
        >
          <div className="wrap">
            <h2 className="mb-8 font-heading text-[32px] leading-tight font-normal md:text-[48px]">
              Reader themes and settings
            </h2>
            <TabsTour />
          </div>
        </section>

        {/* Storage and questions. */}
        <section
          id="storage"
          className="screen"
          style={{ "--h": 1, "--hm": 2 } as React.CSSProperties}
        >
          <div className="wrap">
            <div className="grid flex-1 gap-12 md:grid-cols-12">
              <div className="md:col-span-5">
                <h2 className="font-heading text-[32px] leading-tight font-normal md:text-[48px]">
                  Storage model and offline use
                </h2>
                <p className="mt-5 max-w-[52ch] text-base leading-relaxed text-foreground/80">
                  Iridium links folders you choose through Android Storage Access Framework and
                  reads EPUB files in place. It never copies a book, and it stores only cover
                  thumbnails and reading state on your device.
                </p>
                <Card className="mt-10">
                  <CardContent className="space-y-4 pt-2">
                    {[
                      { Icon: FolderOpen, label: "Folders you choose stay linked" },
                      { Icon: BookOpen, label: "EPUB files read in place" },
                      { Icon: Bookmark, label: "Reading state stored on the device" },
                    ].map((row) => (
                      <p key={row.label} className="flex items-center gap-3 text-base">
                        <span className="grid size-9 place-items-center rounded-lg bg-primary/15 text-primary">
                          <row.Icon className="size-4" aria-hidden="true" />
                        </span>
                        {row.label}
                      </p>
                    ))}
                  </CardContent>
                </Card>
              </div>
              <div id="questions" className="md:col-span-6 md:col-start-7">
                <p className="text-lg font-medium">Questions</p>
                <Accordion defaultValue={["copy"]} className="mt-4">
                  {QUESTIONS.map((item) => (
                    <AccordionItem key={item.value} value={item.value}>
                      <AccordionTrigger className="py-4 text-base">{item.q}</AccordionTrigger>
                      <AccordionContent>
                        <p className="text-base leading-relaxed text-foreground/80">{item.a}</p>
                      </AccordionContent>
                    </AccordionItem>
                  ))}
                </Accordion>
              </div>
            </div>
          </div>
        </section>

        {/* Close and footer: one screen. */}
        <footer className="screen" style={{ "--h": 1, "--hm": 1 } as React.CSSProperties}>
          <div className="wrap">
            <div className="flex flex-1 flex-col">
              <h2 className="max-w-[20ch] font-heading text-[40px] leading-[1.05] font-normal md:text-[52px]">
                Read your EPUBs in place
              </h2>
              <p className="mt-5 max-w-[52ch] text-lg leading-relaxed text-foreground/85">
                Download the APK, point Iridium at a folder, and start reading.
              </p>
              <div className="mt-8">
                <Button
                  render={<a href={RELEASES_URL} />}
                  className="m-press h-12 px-6 text-base"
                >
                  Download the APK
                </Button>
              </div>
              <div className="mt-auto grid gap-6 pt-16 md:grid-cols-3">
                {["Runs on Android 7.0 or newer", "Five reading themes, set per book", "Full-text search inside your books"].map(
                  (fact) => (
                    <p key={fact} className="text-base leading-relaxed text-foreground/80">
                      {fact}
                    </p>
                  ),
                )}
              </div>
            </div>
            <Separator className="my-8" />
            <div className="flex flex-col gap-4 pb-2 md:flex-row md:items-center md:justify-between">
              <p className="text-sm text-muted-foreground">Iridium, 2026</p>
              <nav className="flex gap-6" aria-label="Project links">
                <a href={REPO_URL} className="inline-flex min-h-[44px] items-center text-sm text-foreground/80 underline-offset-4 hover:underline">
                  GitHub repository
                </a>
                <a href={RELEASES_URL} className="inline-flex min-h-[44px] items-center text-sm text-foreground/80 underline-offset-4 hover:underline">
                  Releases
                </a>
              </nav>
              <p className="text-[13px] text-muted-foreground">
                Screenshots from the app on a Pixel 10a.
              </p>
            </div>
          </div>
        </footer>
      </main>
    </>
  );
}
