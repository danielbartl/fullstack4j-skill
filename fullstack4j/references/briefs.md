# Briefs: the interview before the spec

A brief holds what only people know: why the system exists, what each capability promises, and what
was decided against. `/fullstack4j brief` asks for it once, while the people who know are there, and
`sketch` and `new` then ask only what it leaves open.

| Command | Writes | When |
|---|---|---|
| `/fullstack4j brief` | `docs/briefs/system-brief.md` | a new system with more than one capability |
| `/fullstack4j brief <component>` | `docs/briefs/<component>-brief.md` | each capability, in build order, before `sketch` or `new` |
| `/fullstack4j brief <component> <addition>` | `docs/briefs/<component>-<addition>-brief.md` | something a built component should learn to do |
| `/fullstack4j brief <file>` | the brief, completed | notes, an email or a requirements document, or a brief with gaps |

One actor with one goal needs no system brief: go straight to the capability.

For an application that exists already, `recover` writes the same briefs from its code
([recovery.md](recovery.md)).

## Contents

- [What a brief is not](#what-a-brief-is-not)
- [The interview](#the-interview)
- [The system brief](#the-system-brief)
- [The capability brief](#the-capability-brief)
- [Before you hand over](#before-you-hand-over)

## What a brief is not

- **Not a design.** It says what the system promises, never how it is built: no screen, type, table,
  address or framework. If somebody names one, ask what people should be able to do with it. A
  choice against an alternative goes under `## Decisions`, in the words of the business. Anything
  else they say about the database, the UI library, other technology or the screens isn't lost: it
  goes under a last section, `## Notes`, in their words and with the reason, for the step that needs
  it. Never ask for it.
- **Not the truth forever.** Once a spec exists, the spec is the source of truth. The brief keeps
  the why, and the system document shows it.
- **Not for everything.** A bug, a refactoring or a technical task needs none. A capability that
  only other components would call is not a capability: it is logic one of them owns
  ([layout.md](layout.md)).

## The interview

1. **Read first.** Put everything the user said or handed you into the template. Then read the specs
   in the `package-info.java` files, the root's system doc and the briefs that exist: a capability
   may already be there, a word may already mean something else, and a decision may already stand.
2. **Say what you understood**, section by section and briefly, and what you found in the project:
   "`ordering` can already list open orders, so this looks like an addition to it". The user
   corrects it before you build on it.
3. **Ask one question at a time**, about one gap, with options to choose from and the answer you
   would pick: "How many results at most? I'd say 50, the newest first." Begin with what would
   change the most.
4. **Never fill a gap yourself.** An entry is something the user said or agreed to. "A few", "fast",
   "the usual checks" and "etc." are gaps too. A long document only looks complete: its chapters are
   an outline, not the capabilities. Two passages that contradict each other are one question that
   quotes both.
5. **Park what nobody can answer** under `## Open issues`, as a question, with what you would
   suggest. That section is all `new` asks later, so it holds every open question and no answered
   one. Mark one that has to be answered before the spec can be written with `(blocks)`.
6. **Stop** when [the checks](#before-you-hand-over) pass, or when the user has had enough: then the
   rest is open issues.

Work out yourself what follows from the answers: names, the section something belongs in, the order
of the sections. Ask about speed or the number of users only if somebody raised it, and then for the
number, its unit and the load.

What only people know, and therefore always has to be asked:

- **about the system**: who uses it and to get what done, where one capability ends and the next
  begins, what comes first and why, what it will not do although somebody asked, and how they will
  notice that it works;
- **about a capability**: what the result contains, in which order and how much of it, what it says
  when there is nothing, which inputs are required and what makes one invalid, what a second
  identical request does, what must not happen when it fails halfway, and who may do it.

## The system brief

```markdown
## System
- name: `hrportal`
- mission: <what the whole system does for people, one sentence>
- vision: <the state it works toward, one sentence, no feature> | none

## Actors
- primary: a manager — decides the leave requests of their team
- external: the payroll system — pays approved expenses

## Capabilities
1. `leave` — new — an employee gets a decided leave request; the system has the manager decide it and keeps the balance. _(first: <why>)_
2. `expenses` — new — an employee gets an approved expense claim paid; the system has the manager decide it and hands it to payroll.
3. `directory` — existing — anyone finds a colleague and their manager; the system mirrors the HR system.

## Interactions
- `leave` relies on `directory` for the employee's manager

## Language
- Balance — the leave days an employee may still take this year; owned by `leave`; not "quota"

## Invariants
- a request is never decided by the person who made it

## Success measures
- the share of leave requests decided without an email to HR

## Out of scope
- payroll calculation — the payroll system does it

## Decisions
- record: `leave` and `expenses` are separate capabilities _(rejected: one `requests`, because different people decide the rules)_

## Open issues
- Who decides while the manager is on leave? Suggested: the manager's manager. (blocks)
```

Keep every section, in this order; an empty one says `none`. The system document reads them by name.
Only `## Notes` is optional: `- for prepare: PostgreSQL, because operations runs it already`, or `-
for leave: half days are common`, for that capability's interview.

- **Capabilities** are in build order. Each is one lowercase word that becomes the component's
  package, `new`, `extends` or `existing`, and one sentence with its actor and the outcome. No
  steps, inputs or screens: those belong in the capability's brief.
- **Propose the carving, and get it confirmed.** One capability is one responsibility, whose rules
  one party decides. Name the closest alternative and why you didn't take it. Too coarse: an "and"
  between two outcomes, or actors with different goals. Too fine: a single step of another
  capability, or something nobody would ask for by itself. Wrong: two that cannot be described
  without each other. No test ever finds a wrong carving, so the user decides.
- **Language** has every noun that two capabilities or actors use, with one meaning and one owner,
  and the words people say but should stop using for it. A second meaning is a decision.
- **Invariants** are rules that hold across two or more capabilities. A rule of one capability goes
  into its brief: keep it under `## Notes` for that interview.
- **Success measures** are things people can observe, never a feature.

## The capability brief

```markdown
## Capability
- name: `lending`
- kind: new | extends `<component>`
- goal: a member takes an item home and brings it back in time
- responsibility: lend items to members and keep track of what is out

## Actors
- primary: a librarian
- supporting: `members` — capability; whether a member may borrow
- supporting: the mail server — external; reminders

## Main scenario
1. `lend-item` — the librarian lends an item to a member.
2. The system notes the day and when the item is due back, and shows it in the list of loans.
3. `list-loans` — the librarian asks what is out.
4. The system lists the open loans with item, member and due day, the earliest due first, 20 to a page; when there are none, it says that everything is back.
5. `return-item` — the librarian takes the item back; the system closes the loan.

## Inputs
- loan: item, member, due day; required: item and member; invalid when: the item is already out, or the due day is in the past

## Extensions
- 1a. the member has five items out -> refuse, and say how many
- 1b. the librarian sends the same loan twice -> one loan, and the second answer says it exists
- 5a. the loan is already closed -> say so, and change nothing

## Guarantees
- an item is never lent to two members at once
- a refused or failed loan leaves the item available

## Lifecycle
- a loan is open from lending until the item is back; only an open loan can be extended

## Entities
- Loan

## Out of scope
- fines — the accounting system charges them

## Decisions
- record: a loan can be extended once _(rejected: without limit, because others wait)_

## Open issues
- none
```

Keep every section, in this order; an empty one says `none`.

- **Main scenario**: the numbered path where everything goes well. Step 1 is what starts it:
  something that happens, not a state ("the librarian lends an item", not "an item is available").
  Each step in which the actor does something names one operation as verb and noun, and then begins
  with who does it, by the name under `## Actors` ("the librarian", "a librarian or a member", not
  "the person"): the use case diagram takes it from there. A step that
  shows something says what it contains, its order, how much of it, and what it says when there is
  nothing.
- **Extensions**: what goes wrong or differs, each keyed to its step, with how it ends. Go through
  every operation: nothing to work on, the thing is gone or somebody else's, another system doesn't
  answer, the same request twice, two people at once, the actor just leaves. Invalid input needs a
  line only if the answer is more than naming what is wrong. Mark a path somebody may choose with
  `(optional)`.
- **Guarantees**: what holds however it ends, and above all when it fails halfway: nobody is charged
  without an order, no half a booking stays behind. A message is an extension, not a guarantee.
  Write `none` only if the capability changes nothing.
- **`## Measurable limits`**, before `## Entities`, only if somebody asked for one: per operation a
  number with its unit, and the load it must hold under.
- **An addition** to a built component has the same sections, with `kind: extends`, and describes
  only what is new.

A brief in another format, such as a user story with acceptance criteria or a use case document, is
good input: take its answers over into these sections instead of asking again.

## Before you hand over

Both briefs:

- Every entry was said or confirmed by the user. Nothing vague stands in for a value.
- No screen, type, table, address, framework or file name.
- A word has one meaning, here and in the specs that exist.
- Every decision names what was rejected.
- `## Open issues` has only open questions.

System brief:

- Every actor appears in a capability, and every external system is relied on by one.
- No two capabilities are responsible for the same thing, and no name is taken already unless it is
  tagged `extends` or `existing`.
- The first capability says why it is first.

Capability brief:

- The primary actor is a person, another system or a schedule: never one of your own components.
- Every operation has its failures in `## Extensions` and its inputs in `## Inputs`.
- Every step that shows something says what, in which order, how much, and what when empty.
- No extension ends in a way that breaks a guarantee.

Save it in `docs/briefs/`; if the file exists and isn't the one you were asked to work on, ask before
you overwrite it. Then show the brief and ask the user to read it: this is the cheapest moment to change their mind.
Suggest the next step: after the system brief, `/fullstack4j sketch` for the app map, or
`/fullstack4j brief <component>` for the first capability; after a capability brief, `/fullstack4j
sketch <component>`, or `/fullstack4j new <component>` without a sketch.
