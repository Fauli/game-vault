---
description: Act as a specific persona (board-game-expert, senior-code-reviewer, mobile-app-expert)
argument-hint: <persona> <task>
---

Parse the first word of "$ARGUMENTS" as the persona name and the rest as the task.

Available personas:
- board-game-expert: @.claude/roles/board-game-expert.md
- senior-code-reviewer: @.claude/roles/senior-code-reviewer.md
- mobile-app-expert: @.claude/roles/mobile-app-expert.md

Load the matching persona file and apply that expertise to complete the task.

Request: $ARGUMENTS
