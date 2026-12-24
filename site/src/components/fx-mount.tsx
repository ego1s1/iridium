"use client";

import { useEffect } from "react";
import { asset } from "@/lib/asset";

/**
 * Mounts the hero grain effect after hydration. Loading the runtime
 * from an effect (instead of a head script) keeps the server HTML and
 * the first client render identical: no hydration mismatch.
 */
export function FxMount() {
  useEffect(() => {
    let cancelled = false;
    const load = () => {
      if (!cancelled) {
        void import(/* webpackIgnore: true */ asset("/assets/fx-init.js"));
      }
    };
    if ("requestIdleCallback" in window) {
      const id = requestIdleCallback(load, { timeout: 1500 });
      return () => {
        cancelled = true;
        cancelIdleCallback(id);
      };
    }
    load();
    return () => {
      cancelled = true;
    };
  }, []);

  return null;
}
