"use client";

import { Suspense } from "react";
import { TodayScreen } from "@/components/today-screen";

export default function TodayPage() {
  return (
    <Suspense>
      <main className="mx-auto w-full max-w-xl md:py-2">
        <TodayScreen />
      </main>
    </Suspense>
  );
}
