# Implementation Selection

I did not want to grab the first validator I recognized and start coding.
The task makes implementation choice part of the work, so I spent some time
looking at what would actually make sense for the annotation suite.

The main thing I needed was not just “a validator that supports JSON Schema”.
For the annotation suite, I need to be able to recover:

- where an annotation was produced
- which keyword produced it
- what schema location it came from
- what value was attached to it

That ruled out some otherwise convenient choices.

## What I Looked At

### AJV

AJV was an easy place to start when I was thinking about quick experiments, but
it did not feel like the best final target for this repository. The core problem
here is not ordinary validation. It is getting annotation output back in a form
that a harness can compare cleanly.

So AJV was useful to think about, but I did not keep it.

### `python-jsonschema`

I also looked at `python-jsonschema` while exploring options. It is a useful
reference point, but I did not want this repository to turn into a Python
submission.

So I moved on.

### `@hyperjump/json-schema`

Hyperjump was the most useful exploration target for me early on. It helped me
understand the practical side of the annotation suite:

- what the assertions look like
- how expected vs actual comparison needs to work
- how schema locations end up needing normalization

That made it a good place to prototype and learn the shape of the problem.

I still did not keep it as the final target. Once I understood the suite well
enough, I wanted the final repository to be centered on a different
implementation choice.

### `networknt/json-schema-validator`

Networknt ended up being the final target because it gave me what I needed for
the actual harness:

- current draft support, including 2020-12
- annotation collection controls
- structured output I could inspect
- a reasonable implementation to wrap with a standalone harness

That was enough to make it the best final choice for this repository.

## Why I Kept Networknt

By the time I moved from exploration to the final repo, networknt was the one
that made the most sense to keep working on.

It let me do all the parts I wanted in one place:

- make a real target choice I could explain
- build a runnable harness around it
- run the suite and get concrete results back

That is why this repository ended up as a networknt harness instead of staying
as a smaller exploration prototype.

## Sources

- networknt/json-schema-validator README:
  https://github.com/networknt/json-schema-validator
- JSON Schema Test Suite:
  https://github.com/json-schema-org/JSON-Schema-Test-Suite
