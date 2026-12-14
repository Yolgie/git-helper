# Git Helper

A Kotlin command-line tool for batch Git operations across multiple repositories.

## Features

- **Status Check**: View status of all Git repositories in a directory
- **Batch Fetch**: Fetch all repositories at once
- **Batch Push**: Push all repositories (skips those with uncommitted changes)
- **Uncommitted Files**: List repositories with uncommitted changes
- **Unpushed Commits**: List repositories with unpushed commits (requires an upstream branch)
- **Branches**: Show the current branch of each repository, with optional filtering

## Prerequisites

- Java 17+ (to run the tool and to build it)
- Git installed and on the `PATH`

Gradle does not need to be installed: the included wrapper (`./gradlew`, or `gradlew.bat` on Windows) downloads it.

## Installation

Build a runnable distribution:

```bash
./gradlew installDist
```

This creates `build/install/git-helper/` with start scripts for Linux/macOS (`bin/git-helper`) and Windows (`bin/git-helper.bat`).
Put that `bin` folder on your `PATH`, or point an alias/shortcut at the script.

During development you can also run it straight through Gradle:

```bash
./gradlew run --args="status ~/workspace"
```

## Usage

```bash
git-helper <command> [base_directory] [options]
```

`base_directory` defaults to the current directory. Repositories are searched recursively below it.

### Commands

- `status` - Show status of all Git repositories
- `fetch` - Fetch all repositories
- `push` - Push all repositories (skips repos with uncommitted changes)
- `uncommitted` - Show repositories with uncommitted changes
- `unpushed` - Show repositories with unpushed commits
- `branches` - Show the current branch of each repository (both `main` and `master` count as the main branch)
  - `--not-main` - Show only repositories NOT on the main branch
  - `--main` - Show only repositories on the main branch
  - The two flags are mutually exclusive, and may appear before or after the base directory

### Exit codes

- `0` - success (also when run without a command, which prints the usage)
- `1` - unknown command, or conflicting options (`--main` together with `--not-main`)

Failures of individual git commands inside a repository don't change the exit code yet (see the wishlist).

### Examples

```bash
# Status of all repos below a directory
git-helper status ~/workspace

# Repos with work that still needs committing or pushing
git-helper uncommitted
git-helper unpushed

# Repos that are not on main/master
git-helper branches ~/workspace --not-main
```

## Testing

```bash
./gradlew test
```

The tests create real Git repositories in temporary directories (clean, modified, staged, untracked, ahead of origin, on feature/master branches) and check each command's output against them.

## CI

The `Tests` workflow (`.github/workflows/tests.yml`) runs the test suite on Linux and Windows for every pull request and every push to `master`.

## How It Works

The tool recursively searches for Git repositories (directories containing a `.git` entry) in the specified directory and runs the requested operation on each one. It skips push operations for repositories with uncommitted changes.

## Roadmap

Planned features and improvements are collected in [future-wishlist.md](future-wishlist.md).

---

*This code was created with [Claude](https://claude.ai) AI assistant.*
