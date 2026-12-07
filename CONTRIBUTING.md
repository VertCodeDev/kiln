# Contributing to Kiln

Thanks for helping out. Here is how to get a change in.

## Before you start

- For a bug, open an issue with the bug report template first.
- For a bigger change or a new feature, open an issue to talk about it before you write the code.
- Small fixes (typos, docs, clear bugs) can go straight to a pull request.

## Building

You need Java 25 for the build. Gradle downloads it for you if it is missing.

```
./gradlew build
java -jar modules/cli/build/libs/kiln.jar build -p examples/demo
```

`./gradlew build` runs every test. The demo build should end with 0 errors.

## Pull requests

- Keep each pull request about one thing.
- Add or update tests for what you change.
- Use short [conventional commit](https://www.conventionalcommits.org/) messages, for example
  `fix(menu): keep the title marker on bedrock`.
- Update the README or the wiki when you change how something is used.
- Do not add real server packs, textures or names to the repo. Use the placeholder art in
  `examples/demo`.

## License

Kiln is licensed under the [MPL-2.0](LICENSE). By sending a pull request you agree that your
change is released under the same license.
