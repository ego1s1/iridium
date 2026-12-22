/**
 * Iridium brand mark: the launcher open-book glyph, converted from the
 * app vector drawable and recoloured to the site palette (gold pages,
 * dark ribbon and page lines) so it matches the surrounding design.
 */
export function BrandMark({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 108 108" className={className} aria-hidden="true" focusable="false">
      <g transform="translate(54 54) scale(0.78) translate(-54 -54)">
        <path
          fill="#C9A876"
          d="M24,38.5 C24,36.8 25.3,35.4 27,34.9 C35.5,32.5 44.5,33 52,36.8 L52,73.2 C44.5,69.6 35.5,69.3 26.8,71.6 C25.2,72 24,70.8 24,69.1 Z"
        />
        <path
          fill="#C9A876"
          d="M84,38.5 C84,36.8 82.7,35.4 81,34.9 C72.5,32.5 63.5,33 56,36.8 L56,73.2 C63.5,69.6 72.5,69.3 81.2,71.6 C82.8,72 84,70.8 84,69.1 Z"
        />
        <path fill="#8A6A44" d="M65,34.4 L73,34.4 L73,53.5 L69,50 L65,53.5 Z" />
        <path
          fill="none"
          stroke="#171310"
          strokeWidth="2.1"
          strokeLinecap="round"
          d="M31.5,43.5 Q39.5,42 46.5,44 M31.5,51 Q39.5,49.5 46.5,51.5 M31.5,58.5 Q39.5,57 46.5,59"
        />
        <path
          fill="none"
          stroke="#171310"
          strokeWidth="2.1"
          strokeLinecap="round"
          d="M61.5,58.5 Q68.5,57 76.5,58.5 M61.5,65 Q68.5,57 76.5,65"
        />
      </g>
    </svg>
  );
}
