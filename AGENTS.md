# Agent Instructions

ROTDB is a RuneScape 3 combat calculator and rotation planner. Priorities, in order: accuracy, UX and speed,
maintainability.

Agents may write code here. The maintainer approves the plan, understands every change, and is the only one who merges.

## Making a change

1. Agree a short plan first: behaviour, files, design, test cases with expected values, and size.
2. Keep it under 250 changed lines (added plus deleted, excluding tests, styling and generated files). Split anything larger.
3. Prefer clear, conventional code over clever or prematurely optimized code. Leave unrelated code alone.
4. Existing tests must pass, and a new test must fail without the change. Add no new lint errors.
5. Work on a branch and open a pull request. Say what changed, why, and what wasn't verified.

## Restrictions

- **Calculator (`src/main/java/com/rotdb/calculation/`):** change only files named in the agreed plan. Expected values
  in tests come from in-game observation or a cited source, never from the implementation.
- **Game behaviour:** never infer it from the code. Changes to it need an in-game check before merging.
- **Boundary:** the calculator takes combat state and returns results. Timeline and sequencing logic stays out of it.
- **Architecture:** modular monolith, organised by domain.

## Checks

```
./mvnw test        # needs a local PostgreSQL database; applies Flyway migrations to it
cd frontend && npm run typecheck && npm test && npm run build && npm run lint
```

The old page has known lint errors. The new one must have no errors or warnings:
`npx eslint src/calculator --max-warnings 0`, run in `frontend/`.
