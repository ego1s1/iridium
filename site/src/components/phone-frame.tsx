import { cn } from "@/lib/utils";

export function PhoneFrame({
  src,
  alt,
  className,
}: {
  src: string;
  alt: string;
  className?: string;
}) {
  return (
    <div
      className={cn(
        "rounded-[2rem] bg-[#100d0a] p-2 shadow-[0_24px_48px_rgba(0,0,0,0.45)] ring-1 ring-foreground/15",
        className,
      )}
      style={{ aspectRatio: "1080 / 2424" }}
    >
      <div className="h-full w-full overflow-hidden rounded-[1.6rem]">
        <img src={src} alt={alt} width={440} height={988} loading="lazy" decoding="async" className="h-full w-full object-cover object-top" />
      </div>
    </div>
  );
}
