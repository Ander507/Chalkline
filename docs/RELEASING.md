# Releasing

Nothing is published automatically. Uploading takes three deliberate steps: starting the workflow, turning the upload on, and approving it.

## Before the first release

Things only the owner can do:

1. Check the name. A World of Warcraft addon called ChalkLine exists; it is another game and does something else, but search results will show both.
2. Keep private vulnerability reporting on under Settings > Security, because [SECURITY.md](../SECURITY.md) points to it.
3. Create the environment `release` with yourself as required reviewer. Without a reviewer the upload would not wait for anyone.
4. Create the projects on Modrinth (slug `chalkline`) and CurseForge, using the [store text](STORE.md). Both check a new project by hand.
5. Add `MODRINTH_TOKEN` (the rights to create versions and read projects) and `CURSEFORGE_TOKEN` as secrets of the environment, and the variables `MODRINTH_ID` (the project ID of eight characters, not the address) and `CURSEFORGE_ID` (the project number).

## Every release

1. Set `mod_version` in `gradle.properties`. The ending decides the kind: `-alpha.1` is alpha, `-beta.1` and `-rc.1` are beta, none is a stable release.
2. Write the section in `CHANGELOG.md`.
3. Run the in-game scenarios and look at the pictures. Put a Minecraft version in `verified` in `versions.json` only after that. **Only verified versions are announced on the stores**, and a file without any is not uploaded.
4. Start the Release workflow with upload off. It builds everything, checks that no file is missing, writes the checksums and simulates the upload.
5. Start it again with upload on, and approve it. GitHub gets a draft that you publish yourself. The stores get the files right away.

## When an upload fails halfway

Files that arrived stay there. If one whole store failed, start the Release workflow again with that store chosen under `store`. Otherwise repeat only the missing file, with the same jars from the workflow's `release-files` artifact in `release/`:

```sh
./gradlew -p publish publishModrinth_fabric_26.4.1 -Pupload=true -Pstore=modrinth -Pmodrinth_id=<id>
./gradlew -p publish publishCurseforge_neoforge_1.21.11 -Pupload=true -Pstore=curseforge -Pcurseforge_id=<number>
```

## Try it locally

```sh
./gradlew -p publish check          # what would be uploaded
./gradlew -p publish publishMods    # dry run, sends nothing
```
