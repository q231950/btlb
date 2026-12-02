# 1. Record architecture decisions

Date: 2026-12-02

## Status

Proposed

## Context

The Android app is new and is built step by step (see [`../PLAN.md`](../PLAN.md)). Decisions about it need to be written down where the code lives, so that later steps, reviewers and the iOS side can see why things are the way they are.

## Decision

We record architecture decisions for the Android app as Architecture Decision Records, as [described by Michael Nygard](http://thinkrelevance.com/blog/2011/11/15/documenting-architecture-decisions), in `android/adr/`, numbered `NNNN-title.md`. This is the same format as `doc/adr/` in q231950/paper. A decision that is replaced keeps its file and gets the status "Superseded by NNNN".

## Consequences

Each step of the plan that makes or changes a decision adds or updates an ADR in the same pull request. All ADRs start as Proposed and become Accepted when the person agrees.
