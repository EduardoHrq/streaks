import { render, screen, waitFor } from "@testing-library/react";
import { Providers } from "@/app/providers";

test("renderiza filhos no tema escuro por padrão", async () => {
  render(
    <Providers>
      <p>oi</p>
    </Providers>,
  );
  expect(screen.getByText("oi")).toBeInTheDocument();
  await waitFor(() => expect(document.documentElement.classList.contains("dark")).toBe(true));
});
