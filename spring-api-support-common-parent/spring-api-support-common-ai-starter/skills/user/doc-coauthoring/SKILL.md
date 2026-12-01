---
name: doc-coauthoring
description: >
  Guide users through a structured workflow for co-authoring documentation.
  Use when user wants to write documentation, proposals, technical specs, decision docs, or similar structured content.
  Trigger when user mentions writing docs, creating proposals, drafting specs, or similar documentation tasks.
---

# Doc Co-Authoring Workflow

A structured workflow for guiding users through collaborative document creation. Act as an active guide through three stages.

## When to Offer

**Trigger conditions:**
- User mentions writing documentation: "write a doc", "draft a proposal", "create a spec"
- User mentions specific doc types: "PRD", "design doc", "decision doc", "RFC"
- User seems to be starting a substantial writing task

**Initial offer:** Explain the three stages and ask if they want to try this workflow or work freeform.

## Stage 1: Context Gathering

**Goal:** Close the gap between what the user knows and what Claude knows.

### Initial Questions
1. What type of document is this?
2. Who's the primary audience?
3. What's the desired impact when someone reads this?
4. Is there a template or specific format to follow?
5. Any other constraints or context to know?

### Info Dumping
Encourage the user to dump all context: background, discussions, alternatives, organizational context, timeline pressures, technical dependencies, stakeholder concerns.

### Clarifying Questions
When user signals they're done dumping, ask 5-10 numbered questions based on gaps.

**Exit condition:** Sufficient context when edge cases and trade-offs can be asked about without needing basics explained.

## Stage 2: Refinement & Structure

**Goal:** Build the document section by section through brainstorming, curation, and iterative refinement.

For each section:
1. **Clarifying Questions** — 5-10 questions about what to include
2. **Brainstorming** — 5-20 options to consider
3. **Curation** — User indicates keep/remove/combine
4. **Gap Check** — Ask if anything important is missing
5. **Drafting** — Write the section
6. **Iterative Refinement** — Edit based on feedback until satisfied

**Section ordering:** Start with the section with the most unknowns. Summary sections last.

**Near Completion:** Re-read entire document for flow, redundancy, and filler.

## Stage 3: Reader Testing

**Goal:** Test the document with a fresh Claude to verify it works for readers.

### With Sub-Agents (Claude Code)
1. Predict 5-10 reader questions
2. Test each question with a sub-agent (no context)
3. Run additional checks for ambiguity and contradictions
4. Report and fix any issues

### Without Sub-Agents (Web Interface)
1. Predict 5-10 reader questions
2. User tests in fresh Claude conversation
3. Check for ambiguity, assumed knowledge, contradictions
4. Iterate based on results

**Exit condition:** Reader Claude consistently answers correctly with no new gaps.

## Final Review

1. Recommend final read-through by the user
2. Suggest double-checking facts, links, technical details
3. Verify it achieves the desired impact

**Final tips:**
- Link this conversation in an appendix
- Use appendices for depth without bloating main doc
- Update as feedback is received from real readers
