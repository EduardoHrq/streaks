import { renderHook, act } from "@testing-library/react";
import { NAV_LABELS_KEY, useNavLabels } from "@/shared/lib/nav-labels";

beforeEach(() => localStorage.clear());
afterEach(() => vi.restoreAllMocks());

test("padrão é false", () => {
  const { result } = renderHook(() => useNavLabels());
  expect(result.current[0]).toBe(false);
});

test("setShow(true) grava '1' e a leitura volta true", () => {
  const { result } = renderHook(() => useNavLabels());
  act(() => result.current[1](true));
  expect(localStorage.getItem(NAV_LABELS_KEY)).toBe("1");
  expect(result.current[0]).toBe(true);
});

test("localStorage que lança não quebra e vale false", () => {
  vi.spyOn(Storage.prototype, "getItem").mockImplementation(() => { throw new Error(); });
  vi.spyOn(Storage.prototype, "setItem").mockImplementation(() => { throw new Error(); });
  const { result } = renderHook(() => useNavLabels());
  expect(result.current[0]).toBe(false);
  expect(() => act(() => result.current[1](true))).not.toThrow();
  expect(result.current[0]).toBe(false);
});
