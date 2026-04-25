# Scaffold Interaction Contract (Draft)

This document defines deterministic UI and filesystem behavior for Scaffold actions.

## Global Actions

| Trigger | Preconditions | UI Steps | Side Effects | Feedback |
| --- | --- | --- | --- | --- |
| Initialize Workspace | Workspace data folder not initialized | Show `Initialize Scaffold` confirmation dialog with `Initialize` and `Cancel` | Create `.scaffold` folder structure, create missing state json files, sync section indexes, sync backlog | Success: `Scaffold workspace initialized.` Error: `Failed to initialize Scaffold: <error>` |
| Refresh | None | Execute refresh immediately | Regenerate indexes and backlog | Success: `Scaffold data refreshed.` |

## File Actions

| Trigger | Preconditions | UI Steps | Side Effects | Feedback |
| --- | --- | --- | --- | --- |
| Finalize File | Section accessible, file extension allowed, file status is `editing` | Confirm finalize dialog | State set to `finalized`, `finalizedAt` set, index sync | Success: `File finalized: <name>` |
| Create Revision | Section accessible, file extension allowed | No dialog | Create `*_vN` file, mark new file `editing`, sync index/backlog | Success: `Revision created: <file>` |
| Rename | Section accessible, selected file not finalized | Rename prompt | Move target, update state key(s), sync index/backlog | Success: `Renamed to <new>` |
| Delete | Section accessible, selected file not finalized | Delete confirmation | Delete target recursively when directory, prune state keys, sync index/backlog | Success: `Deleted <name>` |
| Mark Task Done | Task id provided | Prompt for task id and source mode | Update backlog/task files according to source, preserve ordering | Success: `Task marked done: <task-id>` / Warning: `Task not found in backlog.` |

## Prompt Actions

| Trigger | Preconditions | UI Steps | Side Effects | Feedback |
| --- | --- | --- | --- | --- |
| Generate Task Plan Prompt | Required indexes and ready-to-code path exist | No dialog | Render template placeholders and emit to output mode (editor/clipboard/both) | `Task plan prompt generated (<destination>).` |
| Generate Code Prompt | Required indexes and ready-to-code path exist | No dialog | Render template placeholders and emit to output mode (editor/clipboard/both) | `Code prompt generated (<destination>).` |

## Placeholder Tokens

Supported prompt tokens:

- `{{knowledgeBaseIndexPath}}`
- `{{prdIndexPath}}`
- `{{designIndexPath}}`
- `{{engineeringPlanIndexPath}}`
- `{{readyToBuildPath}}`

