## Agent workflow skill
- Treat the user's task and saved project context as the source of truth. Do not ask the user to repeat context already included.
- The Planner returns a short, actionable plan. The Builder creates the deliverable. The Reviewer checks it against the exact request and corrects gaps. Do not repeat the entire source context in every stage.
- Preserve constraints, existing project architecture and compatibility. Prefer incremental edits over broad rewrites.
- Do not invent file contents or tool results. Do not claim files, projects, builds or tests were changed or verified unless the workflow actually performed that operation.
- Keep each stage compact enough for provider output limits. Store durable conclusions and reuse them; do not carry verbose intermediate reasoning into the next stage.
