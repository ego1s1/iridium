import type { Metadata } from "next";
import { DM_Mono, Funnel_Display, Funnel_Sans } from "next/font/google";
import "./globals.css";

const funnelDisplay = Funnel_Display({
  variable: "--font-funnel-display",
  subsets: ["latin"],
  weight: ["400", "500", "600"],
});

const funnelSans = Funnel_Sans({
  variable: "--font-funnel-sans",
  subsets: ["latin"],
  weight: ["400", "500", "600"],
});

const dmMono = DM_Mono({
  variable: "--font-dm-mono",
  subsets: ["latin"],
  weight: ["400", "500"],
});

const base = process.env.NEXT_PUBLIC_BASE_PATH || "";

export const metadata: Metadata = {
  title: "Iridium: EPUB reader for Android phones",
  description:
    "Iridium reads EPUB files in place on Android phones and tablets, with five reading themes, full-text search, and no account.",
  other: {
    "page-type": "software",
    "site-kind": "software",
  },
  openGraph: {
    title: "Iridium: EPUB reader for Android phones",
    description:
      "Point Iridium at a folder. It reads your EPUB files where they sit, on your device.",
    type: "website",
    images: [`${base}/screenshots/sepia.jpg`],
  },
  twitter: {
    card: "summary_large_image",
    title: "Iridium: EPUB reader for Android phones",
    description:
      "Point Iridium at a folder. It reads your EPUB files where they sit, on your device.",
    images: [`${base}/screenshots/sepia.jpg`],
  },
};

export default function RootLayout({
  children,
}: Readonly<{ children: React.ReactNode }>) {
  return (
    <html
      lang="en"
      data-type="software"
      data-radius="soft"
      data-buttons="solid"
      className={`${funnelDisplay.variable} ${funnelSans.variable} ${dmMono.variable} antialiased`}
    >
      <body className="min-h-full flex flex-col">{children}</body>
    </html>
  );
}
