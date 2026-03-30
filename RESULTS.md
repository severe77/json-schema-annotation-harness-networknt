# Results

## Full Annotation Run

Command:

```bash
node annotation-runner.js --quiet
```

Observed on 2026-03-30 (UTC):

```text
--- annotations/applicators.json ---
result: 15/15 passed | fail: 0

--- annotations/content.json ---
result: 7/7 passed | fail: 0

--- annotations/core.json ---
result: 4/4 passed | fail: 0

--- annotations/format.json ---
result: 1/1 passed | fail: 0

--- annotations/meta-data.json ---
result: 7/7 passed | fail: 0

--- annotations/unevaluated.json ---
result: 20/20 passed | fail: 0

--- annotations/unknown.json ---
result: 1/1 passed | fail: 0

final result
files: 7
cases: 44
tests: 55
pass: 55
fail: 0
compile errors: 0
runtime errors: 0
```

## What The Harness Verifies

- metadata annotations such as `title`, `description`, and `default`
- core annotation behavior
- applicator-driven annotation collection
- unevaluated behavior driven by collected annotations
- unknown-keyword annotation handling

## Why The Result Matters

The important part is not only that Hyperjump passes these suite files, but that
the repository now contains a dedicated, reproducible harness for running them.
The harness resolves suite fixtures, registers schemas, collects annotations,
normalizes schema locations, and compares the observed annotation maps to the
expected assertions from the official suite.
