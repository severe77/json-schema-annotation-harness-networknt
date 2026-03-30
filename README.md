# Networknt Annotation Harness

This repository is my annotation-suite harness for
`networknt/json-schema-validator`.

The basic job of the harness is simple: load the official annotation test
files, run them through networknt with annotation collection turned on, and
check whether the annotations that come back match what the suite expects.

I did not start with networknt immediately. I spent time looking at a few
implementations first and trying small experiments so I could understand what
the annotation suite actually needs from a validator. Once that felt clearer, I
rebuilt the repository around networknt and kept that as the final target.

The short version of why I landed here is that networknt supports current
drafts, exposes annotation collection, and gives structured output that a
harness can inspect. That was enough to make it a reasonable final target for
this repository.

More detail on the implementation choice is in
[IMPLEMENTATION_SELECTION.md](./IMPLEMENTATION_SELECTION.md).

## What It Does

- reads the annotation files under `JSON-Schema-Test-Suite/annotations/tests`
- builds schemas with networknt draft 2020-12 support
- enables annotation collection for each validation run
- gathers annotations by instance location, keyword, and schema location
- compares those annotations against the suite's `assertions`
- prints pass/fail output and useful failure details

## Current Status

The harness compiles and runs.

The current full-suite result is:

`42 passed, 13 failed`

The failures are not all over the place. They mostly cluster around a few
specific areas:

- some metadata annotations are missing
- content annotations are showing up where the suite expects none
- a few schema locations still need better normalization
- some `not` / unevaluated cases still need work

I wrote those up in [RESULTS.md](./RESULTS.md) instead of pretending the
harness was already finished. For this kind of task, the failure pattern is
part of the useful output.

## Build

```bash
mvn compile
```

## Run

Run the full suite:

```bash
mvn exec:java -Dexec.mainClass=AnnotationHarness
```

Run a single file:

```bash
mvn exec:java -Dexec.mainClass=AnnotationHarness -Dexec.args="JSON-Schema-Test-Suite/annotations/tests/meta-data.json"
```

## Example Output

```text
PASS: `title` is an annotation
PASS: `description` is an annotation
FAIL: `deprecated` is an annotation
  assertion: keyword=deprecated at location=
  expected: {"#":true}
  actual: {}
```

## Repository Layout

- `pom.xml` Maven build file
- `src/main/java/AnnotationHarness.java` harness implementation
- `JSON-Schema-Test-Suite/` local copy of the suite files
- `.github/workflows/annotations.yml` CI workflow
