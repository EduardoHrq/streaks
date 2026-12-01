import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { createPortal } from "react-dom";
import { isBlockClick } from "@/shared/lib/block-click";

function setup() {
  const spy = vi.fn();
  render(
    <ul>
      <li onClick={(e) => isBlockClick(e) && spy()}>
        <span>texto</span>
        <button type="button">b</button>
        {createPortal(<span>fora</span>, document.body)}
      </li>
    </ul>,
  );
  return spy;
}

test("click no span chama o spy uma vez", async () => {
  const spy = setup();
  await userEvent.click(screen.getByText("texto"));
  expect(spy).toHaveBeenCalledTimes(1);
});

test("click no botão não chama o spy", async () => {
  const spy = setup();
  await userEvent.click(screen.getByRole("button", { name: "b" }));
  expect(spy).not.toHaveBeenCalled();
});

test("click no texto do portal não chama o spy", async () => {
  const spy = setup();
  await userEvent.click(screen.getByText("fora"));
  expect(spy).not.toHaveBeenCalled();
});
