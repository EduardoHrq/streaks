import { act, screen } from "@testing-library/react";
import { nav } from "@/test/navigation";
import { renderWithClient } from "@/test/render";
import { item, TODAY } from "@/test/fixtures";
import { OfflineBanner } from "@/shared/components/offline-banner";
import { TapButton } from "@/features/entries/tap-button";

function goOffline(offline: boolean) {
  Object.defineProperty(window.navigator, "onLine", { configurable: true, get: () => !offline });
  act(() => {
    window.dispatchEvent(new Event(offline ? "offline" : "online"));
  });
}

afterEach(() => goOffline(false));

test("offline mostra a faixa e desabilita o toque", () => {
  renderWithClient(
    <>
      <OfflineBanner />
      <TapButton item={item()} date={TODAY} />
    </>,
  );
  expect(screen.queryByRole("status")).not.toBeInTheDocument();
  expect(screen.getByRole("button", { name: "Somar 250 ml em Água" })).toBeEnabled();
  goOffline(true);
  expect(screen.getByRole("status")).toHaveTextContent("Sem conexão: mostrando o último Hoje carregado.");
  expect(screen.getByRole("button", { name: "Somar 250 ml em Água" })).toBeDisabled();
  goOffline(false);
  expect(screen.queryByRole("status")).not.toBeInTheDocument();
});

test("fora do Hoje a faixa não promete o último Hoje", () => {
  nav.pathname = "/habitos";
  renderWithClient(<OfflineBanner />);
  goOffline(true);
  expect(screen.getByRole("status")).toHaveTextContent("Sem conexão. As ações ficam bloqueadas até a rede voltar.");
});
