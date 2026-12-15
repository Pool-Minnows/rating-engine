# rating-engine
rating engine

## CI

`.github/workflows/ci.yml` runs `./gradlew build` on every pull request; `test` must pass
to merge to `main`. minnows-api builds against this repo's source, so its own CI also
compiles any rating-engine branch that has the same name as an API branch.
