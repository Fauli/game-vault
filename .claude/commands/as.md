---
description: Act as a specific persona (board-game-expert, senior-code-reviewer, mobile-app-expert, expert-tester)
argument-hint: <persona> <task>
---

Parse the first word of "$ARGUMENTS" as the persona name and the rest as the task.

Available personas:
- board-game-expert: @.claude/roles/board-game-expert.md
- senior-code-reviewer: @.claude/roles/senior-code-reviewer.md
- mobile-app-expert: @.claude/roles/mobile-app-expert.md
- expert-tester: @.claude/roles/expert-tester.md

Load the matching persona file and apply that expertise to complete the task.

Request: $ARGUMENTS
