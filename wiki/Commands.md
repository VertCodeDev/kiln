# Commands

```
kiln init --id <id>        a kiln.yml and an empty pack folder
kiln build                 the generate steps, then both packs into build/kiln/
kiln check                 build without generating and list every problem, notes included
kiln preview               every glyph next to its Bedrock cell (build/kiln/preview.png), and every menu
                           over Bedrock's chest screen (build/kiln/menus/<id>.png)
kiln publish [--dry-run]   build, upload both packs, update the index
```

Every command takes `-p <folder>` for a project that is not the current folder.

Run it with `java -jar kiln.jar <command>` (Java 25). Build the jar with `./gradlew :kiln-cli:jar`;
it lands in `kiln-cli/build/libs/kiln.jar`. A tag `v*` attaches it to a GitHub release.
