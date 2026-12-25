# Security

## Reporting

Use **Report a vulnerability** on the repository's Security tab. Do not open a public issue. Do not include passwords, tokens, server addresses or coordinates; a small made-up file that shows the problem is best.

You get an answer when the report has been read. This is a spare-time project, so no time is promised.

## Supported versions

Only the latest release gets fixes.

## What is worth reporting

- A `.chalkline` file that makes the game crash, hang, use very much memory or write outside `config/chalkline`
- Exported files that contain something that should have been left out
- Anything that makes the mod open a connection or run a program

Imported files are treated as untrusted: size, nesting and counts are checked before anything is used, and text is never interpreted as formatting or commands.
