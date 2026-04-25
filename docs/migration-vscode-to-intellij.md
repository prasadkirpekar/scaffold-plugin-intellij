# Migration Notes: VS Code Extension to IntelliJ Plugin

## Concept Mapping

- VS Code command -> IntelliJ `AnAction`
- VS Code Tree View -> IntelliJ Tool Window + `JTree`
- VS Code workspace state files -> project-local files under `.scaffold`
- VS Code settings -> IntelliJ `PersistentStateComponent` + `Configurable`
- VS Code prompt command outputs -> IntelliJ editor/clipboard output modes

## Behavioral Equivalence

- Same section progression gates
- Same local JSON status model (`editing`, `finalized`)
- Same revision naming convention (`_vN`)
- Same backlog location and sync strategy in ready-to-code
- Same context-rich prompt generation using section indexes + task data

## IntelliJ-specific Notes

- Finalized file locking is enforced through plugin actions and status indicators.
- Metadata sync (index/backlog/state) is handled via service orchestration after mutations.
- Tool window is tabbed by section for quick navigation.
