# Scaffold IntelliJ Plugin

Scaffold is a local-first IntelliJ IDEA plugin for project planning workflows. It stores all data in the project under `.scaffold` and never requires a remote backend.

## Features

- Workspace initialization (`.scaffold`, sections, state files, indexes, backlog)
- Section workflow gates:
  - `knowledgeBase` and `prd` always accessible
  - `design` requires finalized PRD file
  - `engineeringPlan` requires finalized Design file
  - `readyToBuild` requires finalized Engineering Plan file
- File status tracking (`editing`, `finalized`) in `.scaffold/.states/*.json`
- Revision generation (`base_v2.ext`, `base_v3.ext`, ...)
- Backlog sync from ready-to-code markdown task files
- Prompt generation for planning and implementation
- Settings for folder, templates, and output mode (Editor / Clipboard / Both)
- Explicit interaction contract in `docs/interaction-contract.md`

## Build and Run

1. Open project in IntelliJ IDEA.
2. Run:
   - `./gradlew build`
   - `./gradlew test`
   - `./gradlew runIde`
3. In the sandbox IDE, use `Tools -> Scaffold` actions.

## Usage

1. Run `Scaffold Initialize Workspace`.
2. Add planning files in `.scaffold/sections/*`.
3. Finalize files when complete.
4. Create revisions when you need updates.
5. Keep tasks in ready-to-code markdown files and sync backlog.
6. Generate task/code prompts from Scaffold actions.

Prompt templates support path placeholders:

- `{{knowledgeBaseIndexPath}}`
- `{{prdIndexPath}}`
- `{{designIndexPath}}`
- `{{engineeringPlanIndexPath}}`
- `{{readyToBuildPath}}`

## Workspace Layout

- `.scaffold/sections/knowledge-base`
- `.scaffold/sections/prd`
- `.scaffold/sections/design`
- `.scaffold/sections/engineering-plan`
- `.scaffold/sections/ready-to-code`
- `.scaffold/.states`

## Reliability and Safety

- Local-first only
- No telemetry by default
- Deterministic index and backlog regeneration
- Initialization is idempotent and non-destructive
- Existing user files are preserved

## Testing

Covered test areas:
- Section accessibility logic
- Revision generation logic
- File status transitions
- Backlog sync preservation behavior
