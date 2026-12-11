# Contributing to Tech Reborn Forge 1.20.1

Thank you for considering a contribution. This repository is an independently maintained Forge port with a deliberately narrow target: Minecraft `1.20.1` and Forge `47.4.20`.

## Project ownership and review authority

Yaseen maintains this Forge port and is responsible for its technical direction and releases. Contributions and discussion are welcome; however, submitting a pull request does not guarantee acceptance. The maintainer makes the final decision on scope, implementation, dependencies, merge approval, and release timing.

Changes that alter the supported Minecraft/Forge target, add major dependencies, replace core compatibility layers, or substantially diverge from the upstream Tech Reborn behavior should be discussed before implementation.

## Pull request checklist

Before requesting review, confirm the following:

- [ ] The change is relevant to the Forge 1.20.1 port and does not silently change upstream behavior.
- [ ] The project builds with the documented Java and Gradle toolchain, or the pull request clearly explains why a build could not be completed.
- [ ] DataGen has been run when registrations, generators, recipes, tags, models, or world-generation data change; generated output has been reviewed.
- [ ] The affected behavior has been tested in the appropriate client, integrated-server, or dedicated-server environment.
- [ ] Client-only code is not loaded from common/server paths.
- [ ] Forge capability behavior, sided access, and transaction boundaries have been considered where applicable.
- [ ] JavaDoc or inline documentation has been added where it materially improves maintainability.
- [ ] Logging is useful and does not spam logs during normal operation.
- [ ] Unused imports, temporary stubs, test routines, development-only code, and commented-out experiments have been removed.
- [ ] Exceptions and failure cases are handled deliberately; workarounds and known limitations are documented.
- [ ] No unrelated formatting or generated-file churn has been included.

## Code review expectations

Keep changes focused and explain the reason for each non-obvious compatibility decision. Include reproduction steps and relevant logs for bug fixes. Do not claim that a change is tested unless the corresponding test was actually performed.

The maintainer may request revisions, defer a change, or close a proposal that falls outside the project's scope. This keeps the port maintainable and its release target consistent.

## Licensing and attribution

By contributing, you agree that your contribution may be distributed under the project's applicable license. Preserve upstream copyright notices and third-party license requirements. Do not claim authorship of upstream Tech Reborn or RebornCore work when modifying this Forge port.
