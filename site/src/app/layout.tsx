import type { Metadata, Viewport } from "next";
import { Funnel_Sans } from "next/font/google";
import localFont from "next/font/local";
import Script from "next/script";
import "./globals.css";

const funnelDisplay = localFont({
  src: [
    { path: "./fonts/junicode/Junicode-Bold.woff2", weight: "700", style: "normal" },
    { path: "./fonts/junicode/Junicode-BoldItalic.woff2", weight: "700", style: "italic" },
  ],
  variable: "--font-funnel-display",
  display: "swap",
  fallback: ["Georgia", "serif"],
});

const funnelSans = Funnel_Sans({
  variable: "--font-funnel-sans",
  subsets: ["latin"],
  weight: ["400", "500", "600"],
});

const base = process.env.NEXT_PUBLIC_BASE_PATH || "";

export const viewport: Viewport = {
  themeColor: "#171310",
};

export const metadata: Metadata = {
  metadataBase: new URL(`https://ego1s1.github.io${base || "/"}`),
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
      className={`${funnelDisplay.variable} ${funnelSans.variable} antialiased`}
    >
      <body className="min-h-full flex flex-col">
        {children}
        <Script src={`${base}/assets/fx-init.js`} type="module" strategy="afterInteractive" crossOrigin="anonymous" />
      </body>
    </html>
  );
}
