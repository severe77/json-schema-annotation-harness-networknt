# Implementation Selection

## Goal

Build a qualification-task style harness for the official JSON Schema annotation
test suite using an implementation that can expose annotation results through a
public API.

## What I Needed From The Target

- a runnable implementation with annotation support
- a way to collect annotation output without patching private internals
- a stack I could turn into a small, reproducible harness quickly
- a result that would stay focused on annotation behavior rather than generic
  validation tests

## Implementations Considered

### AJV

I initially used AJV in this repository for ordinary validation tests, but it
was not a good fit for the annotation harness itself. The annotation suite needs
per-instance annotation results keyed by schema location and keyword. AJV worked
for `valid` / `invalid` checks in a separate runner, but not as the primary
engine for this annotation task.

Outcome: rejected for the annotation harness.

### `python-jsonschema`

`python-jsonschema` is a strong implementation, but it was not the right target
for this repo because I wanted the harness to stay in a small Node.js codebase
and to use a direct annotation API rather than shift the submission to Python.

Outcome: not selected for this repository.

### `networknt/json-schema-validator`

`networknt` was a serious option because it is a mature Java validator with
annotation-related APIs. I did not choose it for this repository because this
submission was already centered on a Node.js harness, and I wanted one coherent
implementation story rather than a mixed Java/Node deliverable.

Outcome: considered, not selected for this repository.

### `@hyperjump/json-schema`

Hyperjump was the best fit for this codebase. It exposes annotation information
through its experimental annotation plugin, which is exactly what the official
annotation suite needs. That let me write the harness as a thin integration
layer instead of a fork or an implementation patch.

Outcome: selected.

## Why Hyperjump Was Chosen

- The public annotation plugin made annotation collection feasible.
- The harness could stay small and focused on suite execution and result
  comparison.
- The implementation already supports draft 2020-12, which matches the suite
  files bundled in this repository.
- The result is a runnable artifact that demonstrates how to map official suite
  assertions onto real implementation output.

## Scope Of This Submission

This repository is not trying to be a general-purpose JSON Schema test runner.
It is specifically a harness for the official annotation suite against one
implementation, with reproducible CLI and CI execution.

## References

- Hyperjump JSON Schema: https://github.com/hyperjump-io/json-schema
- JSON Schema Test Suite: https://github.com/json-schema-org/JSON-Schema-Test-Suite
