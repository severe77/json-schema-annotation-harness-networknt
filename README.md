# Hyperjump Annotation Suite Harness

A small Node.js harness for the official JSON Schema annotation test suite.

This repository targets `@hyperjump/json-schema` and turns the annotation suite
fixtures into a runnable CLI with pass/fail reporting, per-file execution, and
failure diffs that show which annotation assertion did not match.

## Why This Repo Exists

I built this as a GSoC qualification-task style project focused on annotation
tests rather than ordinary valid/invalid validation tests.

The harness does four things:

- loads suite files from `JSON-Schema-Test-Suite/annotations/tests`
- registers each schema with Hyperjump's draft 2020-12 implementation
- collects emitted annotations through Hyperjump's annotation plugin
- compares actual annotations against the suite's expected assertions

## Target Implementation

The annotation runner in this repo is built around `@hyperjump/json-schema`.

Why Hyperjump:

- it exposes annotation data through a public plugin API
- it can be driven directly from a small standalone Node.js harness
- it supports the draft 2020-12 annotation behavior this suite exercises

Implementation-selection notes are in
[IMPLEMENTATION_SELECTION.md](./IMPLEMENTATION_SELECTION.md).

## Current Result

On this repository state, the full annotation suite in the local test-suite copy
passes:

`55/55 tests passed across 7 annotation files`

Recorded run details are in
[RESULTS.md](./RESULTS.md).

The same full run is exercised in CI through
`.github/workflows/annotations.yml`.

## Requirements

- Node.js 18+
- npm

## Install

```bash
npm install
```

For reproducible installs in CI:

```bash
npm ci
```

## Usage

Run the full annotation suite:

```bash
npm test
```

Run a single suite file:

```bash
node annotation-runner.js meta-data.json
node annotation-runner.js JSON-Schema-Test-Suite/annotations/tests/meta-data.json
```

Use quiet output:

```bash
node annotation-runner.js --quiet
```

Select a release filter for `compatibility` metadata:

```bash
node annotation-runner.js --dialect=2020
```

## Example Output

```text
running annotation tests...

--- annotations/meta-data.json ---
pass | title is collected as an annotation
pass | description is collected as an annotation
fail | deprecated is collected as an annotation
  assertion: keyword=deprecated at location=
  expected: {"#":true}
  actual: missing

result: 6/7 passed | fail: 1
```

## Project Layout

- `annotation-runner.js` annotation-suite harness
- `IMPLEMENTATION_SELECTION.md` target-selection rationale
- `RESULTS.md` captured run results and observations
- `.github/workflows/annotations.yml` CI job for the harness
- `JSON-Schema-Test-Suite/` local copy of the upstream suite

## Notes

- The qualification deliverable in this repo is the annotation harness.
- The runner compares annotation assertions by instance location and keyword.
- If an assertion fails, the runner prints the failing keyword, location,
  expected annotation map, and actual annotation map.

## Upstream Source

- JSON Schema Test Suite: https://github.com/json-schema-org/JSON-Schema-Test-Suite
- Hyperjump JSON Schema: https://github.com/hyperjump-io/json-schema
