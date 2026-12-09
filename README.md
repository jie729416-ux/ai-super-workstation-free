# AI Super Workstation

An Android-first personal AI workspace, built incrementally with a zero-cost-first approach.

## Current stage

Project bootstrap. The Android application, automated APK build, and integrations are not yet implemented.

## Goals

- Android app that can be built from GitHub Actions.
- Start with one AI provider and user-supplied API key.
- Add integrations incrementally, respecting each provider's API, quotas, and terms.
- Keep secrets out of source control.

## Cost and limitations

The project aims to start with a zero-cost setup. Free API tiers and CI minutes may have quotas, regional restrictions, or change over time. This project does not promise unlimited free AI usage or universal integration with every AI product.

## Planned build

The first milestone is a minimal Android app and a GitHub Actions workflow that produces a debug APK. Further automation and multi-provider support will be added only after the basic build is verified.
