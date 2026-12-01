# Toque no bloco e estilo "Cor viva": plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Abrir o detalhe tocando no bloco inteiro e dar ao app inteiro a direção visual "Cor viva", com a navegação flutuante de vidro no celular.

**Architecture:** Só front (`frontend/`). Um helper decide se um clique caiu no "fundo" do bloco. Um componente `HabitBlock` concentra a peça visual principal: fundo tingido, barra de cor e ícone. A direção visual entra pelas variáveis do tema shadcn em `globals.css`, mais uma variável `--on-habit` para texto sobre a cor do hábito. A navegação de vidro é um componente próprio, com a preferência "mostrar nomes" guardada no navegador.

**Tech Stack:** Next.js 16 (export estático), React, Tailwind v4, shadcn/ui (radix-nova), lucide, next-themes, Vitest + Testing Library + MSW.

**Spec:** `docs/superpowers/specs/2026-11-30-agenda-horarios-estilo-design.md`, seções 5 e 6. Este plano cobre as entregas 1 e 2; horários e agenda ficam em `2026-11-30-horarios-e-agenda.md`.

## Global Constraints

- Antes de mexer em APIs do Next, ler `frontend/AGENTS.md` e `frontend/node_modules/next/dist/docs/`.
- O front não calcula estado, sequência nem meta; nada de atualização otimista.
- Cada teste fica ao lado do arquivo que testa.
- Fonte **Figtree** no lugar da Geist; a Geist Mono continua.
- Tema escuro: fundo `#0d0d10`, superfície `#17171c`, borda `#24242a`, texto `#f5f5f7`, texto secundário `#9b9ba6`.
- Bloco: fundo tingido com a cor do hábito, ~16% à esquerda indo até a superfície neutra em ~70% da largura; borda tingida ~22%; **barra de 4 px de ponta a ponta colada na borda esquerda**, cortada pelo canto; ícone num quadrado com a cor a ~26%; cantos ~18 px.
- Botão de toque: tingido (~22%) quando pendente, preenchido na cor do hábito quando feito, com texto e ícone escuros.
- Os quadradinhos da semana são redondos, e os estados mantêm o significado (feito = cheio, parcial = translúcido, perdido = contorno, folga/coberto = tracejado, recaída = vermelho, hoje = contorno claro).
- Vidro **só** na navegação inferior do celular: `backdrop-filter: blur(~14px) saturate(~180%)`, sem filtro SVG. Fica sólido com `prefers-reduced-transparency: reduce`.
- Navegação só com ícones por padrão, com `aria-label` e `aria-current`. Preferência "Mostrar nomes na navegação" guardada no navegador; não vai para a API.
- No desktop, a barra do topo continua, sem vidro.
- Alvos de toque de pelo menos 44 px e contraste de 4,5:1 no texto, nos dois temas.
- "Pronto quando": `npm test && npm run lint && npm run build` passam em `frontend/`.

## Review Focus

1. Clique dentro de um painel aberto a partir da linha (o checklist e o "Corrigir um dia" são portais, e o evento do React borbulha por eles) **não** pode abrir o detalhe. Teste na Task 1.
2. Teclado e leitor de tela: o nome continua sendo um botão focável que abre o detalhe, e o bloco não vira um botão que contém outros botões. Teste na Task 1.
3. Navegador sem `localStorage` (aba privada, armazenamento bloqueado): a navegação aparece só com ícones e nada quebra. Teste na Task 5.
4. Tema claro: a chama e os textos na cor do hábito (amarelo `#fbbf24`, ciano `#22d3ee`) sobre fundo claro ficam abaixo de 4,5:1. A auditoria da Task 7 precisa escurecer esses tons no claro.
5. O conteúdo no fim da lista não pode ficar escondido sob a pílula flutuante (área segura do iPhone incluída). Teste na Task 5 (classe de espaço) e na verificação visual da Task 7.

---

### Task 1: Toque no bloco abre o detalhe

**Files:**
- Create: `frontend/src/shared/lib/block-click.ts`
- Test: `frontend/src/shared/lib/block-click.test.ts`
- Modify: `frontend/src/features/today/today-row.tsx`, `frontend/src/features/habits/habits-screen.tsx` (`HabitRow`)
- Test: `frontend/src/features/today/today-screen.test.tsx`, `frontend/src/features/habits/habits-screen.test.tsx`

**Interfaces:**
- Produces: `isBlockClick(e: React.MouseEvent<HTMLElement>): boolean`. É verdadeiro quando `e.target` é descendente no DOM de `e.currentTarget` e não está dentro de `button, a, input, select, textarea, label, [role="button"], [role="dialog"]` abaixo de `currentTarget`. É falso para cliques vindos de portais, porque `currentTarget.contains(target)` dá falso.

- [ ] **Step 1: Escrever os testes que falham**

`block-click.test.ts`: renderizar um `<li onClick={(e) => isBlockClick(e) && spy()}>` com `<span>texto</span>`, `<button>b</button>` e um portal (`createPortal(<span>fora</span>, document.body)`):
- `click no span → spy chamado 1 vez`
- `click no botão → spy não chamado`
- `click no texto do portal → spy não chamado`

`today-screen.test.tsx`, teste `"tocar no bloco abre o detalhe; o botão de toque não"`:
- clicar no texto `"1.750 / 2.000 ml"` da linha → `nav.push` chamado com `"/habito?id=h-agua"`;
- clicar em `"Somar 250 ml em Água"` → `nav.push` não chamado (com MSW respondendo o increment).

`habits-screen.test.tsx`, teste `"tocar no bloco abre o detalhe; mover não"`:
- clicar na etiqueta de frequência → `nav.push("/habito?id=…")`;
- clicar em `"Mover … para baixo"` → sem `push`.

- [ ] **Step 2: Rodar e ver falhar**

Run: `cd frontend && npx vitest run src/shared/lib/block-click.test.ts src/features/today/today-screen.test.tsx src/features/habits/habits-screen.test.tsx`
Expected: FAIL (`isBlockClick` não existe; `push` não chamado).

- [ ] **Step 3: Implementar**

- `isBlockClick` em `block-click.ts`.
- `TodayRow`: o `<li>` ganha `onClick={(e) => isBlockClick(e) && onOpen(habit.id)}` e `cursor-pointer`. O botão do nome continua como está, para o teclado.
- `HabitRow`: o mesmo, com `router.push(`/habito?id=${habit.id}`)` (usar `useRouter`). O `Link` do nome continua.

- [ ] **Step 4: Rodar e ver passar**

Run: o mesmo comando. Expected: PASS. Depois `npm test` inteiro: PASS.

- [ ] **Step 5: Commit**

```bash
git add frontend/src/shared/lib/block-click.ts frontend/src/shared/lib/block-click.test.ts frontend/src/features/today frontend/src/features/habits/habits-screen.tsx frontend/src/features/habits/habits-screen.test.tsx
git commit -m "feat(front): tocar no bloco do hábito abre o detalhe"
```

### Task 2: Tema base Cor viva (fonte e variáveis)

**Files:**
- Modify: `frontend/src/app/layout.tsx`, `frontend/src/app/globals.css`, `frontend/src/app/manifest.ts`
- Modify (trocar `#0a0a0a` por `var(--on-habit)`): `frontend/src/features/entries/tap-button.tsx`, `frontend/src/features/calendar/day-style.ts`, `frontend/src/features/calendar/month-calendar.tsx`, `frontend/src/features/habits/habit-today-block.tsx`, `frontend/src/features/habits/stat-tiles.tsx`, `frontend/src/features/habits/habit-form.tsx`, `frontend/src/features/habits/habits-screen.tsx`, `frontend/src/features/user/settings-screen.tsx`
- Test: `frontend/src/features/calendar/day-style.test.ts`

**Interfaces:**
- Produces: variável CSS `--on-habit` (texto e ícone sobre a cor cheia do hábito), definida em `:root` e `.dark`. Variáveis do shadcn com os valores Cor viva.

- [ ] **Step 1: Ajustar o teste de `day-style`**

Acrescentar em `day-style.test.ts` o teste `"DONE escreve com a cor de texto sobre o hábito"`: `expect(dayStyle(cell({ state: "DONE" }), blue, false).fg).toBe("var(--on-habit)")`.

- [ ] **Step 2: Rodar e ver falhar**

Run: `npx vitest run src/features/calendar/day-style.test.ts`. Expected: FAIL.

- [ ] **Step 3: Implementar**

- `layout.tsx`: `Figtree` de `next/font/google` com `variable: "--font-sans"`, pesos 400–800, no lugar da `Geist`. `viewport.themeColor: "#0d0d10"`.
- `manifest.ts`: `background_color` e `theme_color` `#0d0d10`.
- `globals.css`, bloco `.dark`:
  - `--background:#0d0d10`, `--card:#17171c`, `--popover:#17171c`;
  - `--foreground` e `--card-foreground`: `#f5f5f7`;
  - `--primary:#f5f5f7`, `--primary-foreground:#0d0d10`;
  - `--secondary`, `--muted` e `--accent`: `#24242a`;
  - `--muted-foreground:#9b9ba6`;
  - `--border:#24242a`, `--input:#2a2a31`;
  - `--on-habit:#0d0d10`;
  - as variáveis `--sidebar-*` acompanham.
- `globals.css`, bloco `:root` (claro): a mesma direção em claro (fundo quase branco levemente frio, superfície branca, borda clara) e `--on-habit:#0d0d10`. Tons finais validados na Task 7.
- `--radius: 0.8rem`, para que `rounded-xl` fique em ~18 px.
- `h1`/títulos de tela: `font-extrabold tracking-tight` onde hoje é `font-bold`.
- Trocar todo `#0a0a0a` dos arquivos listados por `var(--on-habit)`.

- [ ] **Step 4: Rodar e ver passar**

Run: `npm test && npm run lint`. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add frontend/src
git commit -m "feat(front): tema Cor viva com Figtree e cor de texto sobre o hábito"
```

### Task 3: `HabitBlock`, a peça visual do hábito

**Files:**
- Create: `frontend/src/features/habits/habit-block.tsx`
- Test: `frontend/src/features/habits/habit-block.test.tsx`
- Modify: `frontend/src/features/today/today-row.tsx`, `frontend/src/features/habits/habits-screen.tsx`

**Interfaces:**
- Consumes: `isBlockClick` (Task 1).
- Produces:
  - `HabitBlock(props: { color: string; muted?: boolean; selected?: boolean; onOpen?: () => void; className?: string; style?: CSSProperties; children: ReactNode } & ComponentProps<"li">)`. Renderiza um `<li>` com `data-habit-color={color}`, o fundo tingido, a borda tingida e a barra de 4 px (um `<span aria-hidden data-slot="bar">` absoluto, `inset-y-0 left-0 w-1`, `background: color`). Chama `onOpen` só quando `isBlockClick`. Com `muted`, não tinge, usa borda tracejada e a barra a 40%.
  - `HabitIconTile({ icon, color, size? = 36 })`: quadrado arredondado com `color-mix(in srgb, ${color} 26%, var(--card))` e o `HabitIcon` na cor do hábito.

- [ ] **Step 1: Escrever o teste que falha**

`habit-block.test.tsx`:
- `"desenha a barra na cor do hábito"`: o `[data-slot=bar]` tem `style.background` igual a `"rgb(167, 139, 250)"` para `#a78bfa`.
- `"muted não tinge"`: o `style.background` do `li` não contém `color-mix`.
- `"clique no fundo chama onOpen; clique em botão filho não"`.

- [ ] **Step 2: Rodar e ver falhar**

Run: `npx vitest run src/features/habits/habit-block.test.tsx`. Expected: FAIL (módulo não existe).

- [ ] **Step 3: Implementar e usar**

- O fundo do `li` é `linear-gradient(100deg, color-mix(in srgb, ${color} 16%, var(--card)) 0%, var(--card) 70%)`, com `border-color: color-mix(in srgb, ${color} 22%, var(--border))`, `relative overflow-hidden rounded-xl`, e padding esquerdo que dá espaço à barra.
- `TodayRow` passa a usar `HabitBlock`: `muted={!item.due}`, `onOpen`, `HabitIconTile` à esquerda, e a chama com `style={{ color: habit.color }}` no lugar de `text-orange-400`. A animação de entrada em cascata continua.
- `HabitRow` (aba Hábitos) usa `HabitBlock` + `HabitIconTile` no lugar do quadrado de cor cheia.

- [ ] **Step 4: Rodar e ver passar**

Run: `npm test`. Expected: PASS (os testes da Task 1 continuam passando).

- [ ] **Step 5: Commit**

```bash
git add frontend/src/features
git commit -m "feat(front): bloco do hábito tingido com barra de cor"
```

### Task 4: Botão de toque e quadradinhos no estilo novo

**Files:**
- Modify: `frontend/src/features/entries/tap-button.tsx`, `frontend/src/features/calendar/day-chip.tsx`
- Test: `frontend/src/features/entries/tap-button.test.tsx`

**Interfaces:**
- Consumes: `--on-habit` (Task 2).

- [ ] **Step 1: Escrever o teste que falha**

Em `tap-button.test.tsx`:
- `"sim-não pendente fica tingido, feito fica cheio"`: o botão "Marcar … como feito" tem `style.background` contendo `color-mix`. Com `cell DONE`, o botão "Desmarcar …" tem `style.background` igual à cor do hábito.

- [ ] **Step 2: Rodar e ver falhar**

Run: `npx vitest run src/features/entries/tap-button.test.tsx`. Expected: FAIL.

- [ ] **Step 3: Implementar**

- Sim/não sem borda:
  - pendente: `background: color-mix(in srgb, ${color} 22%, transparent)` com o ✓ na cor do hábito;
  - feito: cor cheia com o ✓ em `var(--on-habit)`.
- Anel de quantidade e checklist: o círculo interno usa a mesma mistura de 22% no lugar de `var(--card)` quando não está feito.
- "Recaí" e "Desfazer": `variant="secondary"` com cantos arredondados maiores.
- `DayChip`: `size-6 rounded-full`. Os estilos de estado de `day-style.ts` continuam.

- [ ] **Step 4: Rodar e ver passar**

Run: `npm test`. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add frontend/src/features/entries frontend/src/features/calendar
git commit -m "feat(front): botão de toque tingido e dias redondos"
```

### Task 5: Navegação flutuante de vidro e "Mostrar nomes"

**Files:**
- Create: `frontend/src/shared/lib/nav-labels.ts`, `frontend/src/shared/components/glass-nav.tsx`
- Test: `frontend/src/shared/lib/nav-labels.test.ts`, `frontend/src/shared/components/app-shell.test.tsx`, `frontend/src/features/user/settings-screen.test.tsx`
- Modify: `frontend/src/shared/components/app-shell.tsx`, `frontend/src/features/user/settings-screen.tsx`, `frontend/src/app/globals.css`

**Interfaces:**
- Produces:
  - `NAV_LABELS_KEY = "streaks.navLabels"`.
  - `useNavLabels(): [show: boolean, setShow: (v: boolean) => void]`. Usa `useSyncExternalStore` sobre o `localStorage`, com padrão `false`. Cada leitura e escrita fica em `try/catch`; uma falha vale `false` e não lança. O `setShow` avisa as outras instâncias, para a navegação mudar na hora em que a chave de Ajustes muda.
  - `GlassNav()`: `<nav aria-label="Navegação inferior" className="glass-nav …">` com os três destinos de hoje (`Hoje`, `Hábitos`, `Ajustes`). Cada link tem `aria-label` e `aria-current`; o nome visível só aparece com `show`.
  - Classe CSS `.glass-nav` em `globals.css`.

- [ ] **Step 1: Escrever os testes que falham**

- `nav-labels.test.ts`:
  - `"padrão é false"`;
  - `"setShow(true) grava '1' e a leitura volta true"`;
  - `"localStorage que lança não quebra e vale false"` (com `vi.spyOn(Storage.prototype, "getItem").mockImplementation(() => { throw new Error() })`).
- `app-shell.test.tsx`: trocar o teste da barra inferior.
  - Os links da `"Navegação inferior"` têm nomes acessíveis `["Hoje","Hábitos","Ajustes"]`, `textContent` vazio por padrão e `aria-current="page"` em Hábitos.
  - Com `localStorage.setItem("streaks.navLabels","1")`, o `textContent` mostra os nomes.
  - O conteúdo fica dentro de um elemento com a classe `pb-28`.
- `settings-screen.test.tsx`: `"chave Mostrar nomes na navegação grava a preferência"`. Clicar no switch com nome "Mostrar nomes na navegação" faz `localStorage.getItem("streaks.navLabels")` virar `"1"`.

- [ ] **Step 2: Rodar e ver falhar**

Run: `npx vitest run src/shared src/features/user/settings-screen.test.tsx`. Expected: FAIL.

- [ ] **Step 3: Implementar**

- `.glass-nav`:
  - `position: fixed`, centralizada;
  - `bottom: calc(env(safe-area-inset-bottom) + 12px)`;
  - `border-radius: 9999px`, `padding: 6px`;
  - fundo `linear-gradient(180deg, rgb(255 255 255 / .14), rgb(255 255 255 / .05))`;
  - `backdrop-filter: blur(14px) saturate(180%)` (com o prefixo `-webkit-`);
  - borda `1px solid rgb(255 255 255 / .16)`;
  - `box-shadow: inset 0 1px 0 rgb(255 255 255 / .28), inset 0 -1px 0 rgb(0 0 0 / .25), 0 10px 30px rgb(0 0 0 / .45)`;
  - item ativo com `background: rgb(255 255 255 / .16)`;
  - `@media (prefers-reduced-transparency: reduce)`: fundo sólido `var(--card)` sem `backdrop-filter`;
  - no tema claro, a versão escura do mesmo vidro (preto translúcido no lugar de branco).
- Tamanhos dos itens:
  - só ícone: 50×44 px;
  - com nomes: 66×50 px, com nome de 10 px em 600.
  - Ícones lucide `House`, `ListChecks` e `SlidersHorizontal`, de 21 px.
- `AppShell`: troca a `<nav>` inferior por `<GlassNav />` (só `md:hidden`). O conteúdo passa de `pb-20` a `pb-28 md:pb-0`.
- Ajustes: na seção de tema, um `Switch` com `Label` "Mostrar nomes na navegação" ligado a `useNavLabels`.

- [ ] **Step 4: Rodar e ver passar**

Run: `npm test && npm run lint`. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add frontend/src
git commit -m "feat(front): navegação flutuante de vidro com opção de mostrar nomes"
```

### Task 6: Cor viva nas outras telas

Use a skill `shadcn` para ajustar componentes e variantes.

**Files:**
- Modify:
  - `frontend/src/shared/components/app-shell.tsx` (barra do topo no desktop);
  - `frontend/src/app/(app)/page.tsx` (painel do detalhe);
  - `frontend/src/features/habits/habit-header.tsx`, `habit-today-block.tsx`, `stat-tiles.tsx`, `habit-form.tsx`;
  - `frontend/src/features/calendar/month-calendar.tsx`;
  - `frontend/src/features/entries/day-sheet.tsx`, `checklist-sheet.tsx`;
  - `frontend/src/features/user/settings-screen.tsx`, `login-screen.tsx`;
  - `frontend/src/features/today/today-screen.tsx` (cabeçalho).

**Interfaces:**
- Consumes: `HabitIconTile` (Task 3), tokens (Task 2).

- [ ] **Step 1: Aplicar a direção**

- Cabeçalho do detalhe com `HabitIconTile` de 48 px.
- Bloco "Hoje" do detalhe e números com o mesmo tingido do `HabitBlock`, sem a barra.
- Formulário: os cartões de tipo, as pílulas de frequência e o seletor de cor usam `rounded-xl` e o item escolhido fica tingido com a cor do hábito.
- `Segmented` de Ajustes com a pílula ativa em `bg-secondary text-foreground`.
- Barra do topo no desktop com o fundo `--background`, o item ativo em pílula e o botão "Novo hábito" em `primary`.
- Painéis (`Sheet`, `Dialog`) sólidos na superfície `--card`.

- [ ] **Step 2: Rodar a suíte**

Run: `npm test && npm run lint && npm run build`. Expected: PASS. Se algum teste falhar por mudança de texto, conferir que o texto do spec continua. Ajustar só classes, nunca a regra.

- [ ] **Step 3: Verificar no navegador**

Abrir a configuração `frontend` de `.claude/launch.json` (com o backend do AGENTS.md rodando) e tirar captura de: Hoje, detalhe, formulário, Hábitos, Ajustes e login. Fazer isso em 375×812 e 1280×800, nos temas escuro e claro. Confirmar visualmente: barra de cor de ponta a ponta, fundo tingido e pílula de vidro só no celular.

- [ ] **Step 4: Commit**

```bash
git add frontend/src
git commit -m "feat(front): direção Cor viva em todas as telas"
```

### Task 7: Revisão de design, contraste e tema claro

**Files:**
- Modify: os arquivos que a revisão apontar (`globals.css` e componentes das Tasks 2–6)

- [ ] **Step 1: Revisão contra o spec**

Rodar a skill `impeccable` (crítica) sobre as capturas da Task 6 e a seção 6 do spec. Corrigir o que divergir da direção: barra, tingido, botão, vidro só na navegação, Figtree.

- [ ] **Step 2: Auditoria de contraste e acessibilidade**

Rodar a skill `ui-ux-pro-max` para contraste e alvos de toque, nos dois temas. Itens obrigatórios:
- texto secundário sobre `--card`;
- nome e texto do dia sobre o fundo tingido mais forte (16% de vermelho e de amarelo);
- a chama e os textos na cor do hábito no tema claro. Se não passarem de 4,5:1, usar no claro `color-mix(in srgb, ${color} 60%, var(--foreground))` para texto (Review Focus 4);
- ícones da navegação sobre o vidro com conteúdo colorido por baixo.

- [ ] **Step 3: Verificar no navegador**

Repetir as capturas da Task 6 e conferir:
- o último bloco da lista rola até ficar acima da pílula (Review Focus 5);
- com "reduzir transparência" emulado, a pílula fica sólida;
- com "reduzir movimento" emulado, não há animação.

- [ ] **Step 4: Suíte completa**

Run: `npm test && npm run lint && npm run build`. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add frontend/src
git commit -m "fix(front): contraste e ajustes da revisão de design"
```
