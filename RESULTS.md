# Results

This is the current state of the networknt harness after a full run
against the bundled annotation suite.

I compiled the harness, ran all seven annotation files, and got this result:

`42 passed, 13 failed`

Full summary:

```text
files: 7
cases: 44
tests: 55
pass: 42
fail: 13
compile errors: 0
runtime errors: 0
```

## By File

- `applicators.json`: 13 passed, 2 failed
- `content.json`: 3 passed, 4 failed
- `core.json`: 4 passed, 0 failed
- `format.json`: 1 passed, 0 failed
- `meta-data.json`: 3 passed, 4 failed
- `unevaluated.json`: 17 passed, 3 failed
- `unknown.json`: 1 passed, 0 failed

## What Still Fails

The failures are not random. They mostly fall into a few recognizable groups.

### Metadata Annotations

These are still failing:

- `deprecated`
- `readOnly`
- `writeOnly`
- `examples`

At the moment, those annotations are not being collected the way the suite
expects.

### Content Annotations

`contentMediaType`, `contentEncoding`, and `contentSchema` are still being
reported in cases where the suite expects no annotation result.

### Pattern-Based Schema Locations

Some `patternProperties` annotations are still coming back with local absolute
URIs like:

```text
https://annotation-harness.local/applicators.json/suite/1/schema#/patternProperties/^a
```

when the suite expects a normalized location like:

```text
#/patternProperties/%5Ea
```

So there is still a normalization problem there.

### `not` And Unevaluated Behavior

The remaining unevaluated failures are mostly around `not`, where extra
annotation locations are still showing up in the collected output.

## Quick Check

Running only `meta-data.json` currently gives:

`3 passed, 4 failed`

That file is useful as a quick sanity check because it shows both working
metadata annotations (`title`, `description`, `default`) and missing ones
(`deprecated`, `readOnly`, `writeOnly`, `examples`).

## Where I Would Improve It Next

If I kept pushing on this harness, the next things I would look at are:

- schema-location normalization for encoded pattern pointers
- content annotation handling
- separating harness bugs from real networknt behavior in the remaining cases
