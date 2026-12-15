# Future Wishlist

## Features

- Summarize the changes in each repository (uncommitted work, unpushed commits) using a local LLM.
- Show all checkouts of the same repository side by side (matched by remote URL), with branch and state for each.
- Understand Git worktrees: list them per repository and show their state, both regular worktrees and those created by Claude Code (`.claude/worktrees/`).

## Correctness

- Report Git errors instead of hiding them. When a git command fails (e.g. "detected dubious ownership" on mounted Windows folders), the tool currently shows `Branch: unknown` / `Uncommitted changes: NO`, which looks like a clean repository.

## Packaging & Distribution

- Evaluate producing a single runnable Java distribution (fat JAR) for easier cross-platform usage.
- Explore platform-specific distributions:
  - Linux-friendly release artifact (binary/package)
  - Windows-friendly release artifact (executable/package)
- Add a release workflow that builds and uploads these artifacts for tagged versions.

## Build & Dependency Management

- Move dependency and plugin version definitions into a Gradle Version Catalog (`gradle/libs.versions.toml`).
- Standardize plugin/dependency references to use version-catalog aliases for easier upgrades.
- Add dependency update automation (for example, scheduled checks) once versions are centralized.

## CI/CD Improvements

- Extend CI beyond tests to include formatting/linting and static analysis.
- Add a release pipeline that runs tests, builds distributables, and publishes artifacts on release tags.

## Repository Housekeeping

- Rename the default branch from `master` to `main`:
  - rename it on GitHub (Settings → Branches), which also retargets open PRs
  - update the CI trigger in `.github/workflows/tests.yml` (`push: branches: [master]`) and the README
  - update local clones: `git branch -m master main && git fetch origin && git branch -u origin/main main && git remote set-head origin -a`
