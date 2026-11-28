# AGENTS.md

## Build & Verify
- Use Java 25 and the checked-in Gradle wrapper.
- Run `./gradlew build` before finishing only if the task changes Java source, Java tests, or build settings that affect compilation, testing, or packaging. The build compiles, applies Spotless formatting (`princeOfSpace`), and produces a plain jar in `build/libs/`; it does not use Shadow.
- Skip Gradle entirely for tasks that do not affect the Java build, including standalone changes to documentation, scripts, or tooling configuration. Verify resource changes with a build when they affect plugin metadata or packaging.
- Never hand-format Java; `build` depends on `spotlessApply`. Run `./gradlew spotlessApply` before finishing if you edited Java without building.
- CI checks compilation, tests, and formatting with `./gradlew test spotlessCheck --no-daemon`; unlike the local build, it does not apply formatting.
- Tests use JUnit Platform, with dependencies for unit tests, mocked server tests matching the project's API version, and architecture tests. Architecture guardrails live under `src/test/java/` and analyze production classes only; command behavior has a mocked server example. Keep the compile/test API version aligned with the mock library's supported build. All skipped or aborted tests fail the Gradle test task, including unsupported mock operations. Add or update appropriate tests when changing behavior; do not report compilation or formatting checks as test coverage.
- Do not start runtime servers, deploy scripts, or manual test harnesses; runtime testing is done manually by the maintainer.
- Report build and test results, including any failures or anything that could not be verified.

## Engineering Rules
- **No shortcuts:** Do not add linter suppressions (`@SuppressWarnings`), timing hacks, or workarounds. Fix the root cause.
- **Respect and extend ArchUnit guardrails:** Never weaken, skip, or bypass existing `@ArchTest` rules. When introducing a new module boundary or fixing a structural mistake, add an ArchUnit test with a clear `.because(...)` message instead of adding prose to `AGENTS.MD`.
- **Keep docs synchronized:** Update relevant documentation whenever you change behavior. `README.md` contains the setup command; subsystem references live in `docs/`.
- **Focused changes:** Follow the surrounding code's structure, naming, and patterns. Reuse existing helpers rather than introducing duplicate implementations, and do not add unrelated refactors, dependencies, or features.
- **Keep dependencies aligned:** When updating a dependency, synchronize its build declaration, runtime loading configuration, and plugin metadata wherever applicable. Apply the same checks to automated dependency updates.

## Code Style
- Do not add comments, including Javadocs, to Java source files under `src/`. Use clear names and keep reference documentation outside Java sources.
- The comment restriction applies only to Java sources under `src/`; leave configuration comments, scripts, build files, and third-party license notices unchanged.
- Never use fully qualified names (e.g., `java.util.List`); use imports instead unless disambiguating conflicting simple names.
- Do not extract small logic blocks (~3–5 lines) into their own function; keep them inline unless genuinely reusable or substantially large.

## Design Conventions
- Follow `DESIGN.md` for all player-facing text and interface styling across game modes. It is the single source of truth for the palette, formatting, and reusable visual tokens.
- Keep headings, body text, dynamic values, and interaction hints visually consistent.
- Use consistent success, error, and informational indicators; do not rely on color alone to convey status.
- Include units with durations and other measured values.
- Keep descriptions concise and limited to one idea per line where practical.
- Provide clear navigation labels and meaningful empty states.
- Reuse the colors and styles in `DESIGN.md`; update it before introducing new visual tokens. Keep branding and feature-specific presentation rules there rather than in these general development instructions.

## Project Map & Reference Docs
Keep a short architecture overview and an index of subsystem documentation here as the project grows. Read the relevant doc **before** modifying a subsystem, and update it when behavior changes.

The following is an example from another project, not a description of this template. Its classes, dependencies, API version, and documentation paths do not apply here; replace them with the actual project's equivalents when adopting this structure.

```markdown
## Project Map & Reference Docs
Single-module Minecraft Paper plugin (`api-version: 26.2`, `paper-plugin.yml`, Java 25). Entry point: `ExamplePlugin.onEnable()`.
High-level flow: `TournamentManager` orchestrates tournaments; `TournamentMatchRunner` runs fights; `TournamentScoreboard` renders sidebars (FastBoard); commands use Lamp (`commands/`, auto-listed in help via `@CommandPlaceholder` in `commands/admin/DuelAdminCommand.java`).

Read the relevant doc **before** modifying these subsystems:
- `docs/tournament-flow.md` — bracket seeding, advancement, scheduling, combat/overtime, third-place, map templates & timings.
- `docs/cosmetics.md` — `CosmeticCategory`, `CosmeticsManager`, adding kill effects, message presets, or categories.
```

## CI
- `.github/workflows/CI.yml` — verifies pushes and pull requests to `main`, plus manual runs (`workflow_dispatch`), using Java 25 and `./gradlew test spotlessCheck --no-daemon`.
- CI does not upload jar artifacts, including on manual runs.
- No tag is needed for CI-only changes.
- `.github/dependabot.yml` — checks Gradle dependencies/plugins and GitHub Actions weekly and opens update pull requests. Dependabot uses this configuration, not a separate Actions workflow; updates must pass CI and be reviewed before merging.
- `.github/workflows/release.yml` — runs on tag pushes matching `v*.*.*`, verifies that the tag matches the Gradle version, runs `./gradlew build`, and publishes a GitHub Release containing `build/libs/*.jar`.
- Releases whose tags contain `-` are marked as prereleases.
- Both workflows run `chmod +x gradlew` first; `gradlew` must keep its `100755` Git mode.
- No Maven publishing — GitHub Releases are the distribution channel.

## Release
- The project version lives only in `build.gradle.kts` (`version = "x.y.z"`).
- Derive the jar filename and resource version metadata from that version; do not maintain duplicate hardcoded plugin versions.
- Keep `inputs.property("version", ...)` in `processResources` so version changes invalidate cached output. `paper-plugin.yml` uses `${version}`, and the jar manifest uses the Gradle project version.
- Release sequence:
  bump `version` in `build.gradle.kts` → commit → push `main` → wait for CI to pass → `git tag -a v<x.y.z> -m "Release <x.y.z>"` → `git push origin v<x.y.z>`.
- This sequence documents the maintainer's release process; it does not authorize an agent to push or publish.
- The tag must equal `v` followed by the `build.gradle.kts` version; the release workflow must fail otherwise.

## Git Workflow
- **Maintain atomic commits:** Limit each commit to a single logical, reversible change. Never bundle unrelated refactors, formatting, and feature work.
- Stage only changes belonging to the task and create a commit when complete unless the user asks to review first or not to commit; do not include unrelated user work.
- Use Conventional Commits: `<type>(<scope>): <summary>`. State the exact intent in the subject line; if it sounds vague (e.g., `fix: update code`, `refactor: misc changes`), split the commit.
- Never run `git push`.
- Do not revert or discard changes you did not make.
- Do not amend commits or rewrite history without explicit authorization.
