const base = process.env.NEXT_PUBLIC_BASE_PATH || "";

export function asset(path: string): string {
  return `${base}${path}`;
}

export const RELEASES_URL = "https://github.com/ego1s1/iridium/releases";
export const REPO_URL = "https://github.com/ego1s1/iridium";
