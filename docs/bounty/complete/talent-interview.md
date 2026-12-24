# Talent Interview

An interview that draws out a talent's details: questions chosen by the talent's tags, each answered in markdown, stored with the talent after its description, which serves as the introduction.

## Shape

- `InterviewQuestion(question: String, answer: Markdown)` in `streetlight.model.data`.
- `TalentTag.interviewQuestions`: one to three questions per tag, shared within a category, with a question of its own for some tags.
- `Talent.interview` and `TalentEdit.interview`: `List<InterviewQuestion>`, holding only answered questions once saved.
- `TalentTable.interview`: `jsonb<List<InterviewQuestion>>`, nullable, `null` when empty.
- `InterviewEditor` (`streetlight.web.model`): takes the stored interview and a `Tap` of the questions asked, and holds the entries in its state. Each change to the questions rebuilds the entries: an entry is kept while it has an answer or is still asked, in its order, and each question newly asked is appended blank. Questions are not duplicated.
- `interviewForm` (`streetlight.web.view`): a `formRow` holding a `formSection` per entry, each a `markdownEditor` of its answer.
- `TalentEditor` builds the `InterviewEditor` from its tags and sends only answered entries.
- The tag checkboxes return to `talentEditForm` until a better picker is found.

## Steps

1. 🍻 `InterviewQuestion` and `TalentTag.interviewQuestions`.
2. 🍻 `Talent`, `TalentEdit`, `toEdit`.
3. 🍻 `TalentTable`, `TalentTableDao`; dev DB column.
4. 🍻 `InterviewEditor`.
5. 🍻 `TalentEditor`, `talentDash`.
6. 🍻 `interviewForm`, tag checkboxes, wired in `talentEditForm`.
7. 🍻 Compile.

## Decisions

- `InterviewEditorState` holds `entries: List<InterviewQuestion>` rather than `answers: List<Markdown>`, since the questions now change with the tags and travel with their answers.
- `InterviewEditor` takes a `Tap<List<String>>` of questions rather than the tags, so it serves any record; `TalentEditor` maps its tags to their questions.
- An answer field is found by its question, not its index, since a rebuild can move entries.
- `interviewForm` lives in `streetlight.web.view`, as it takes a model holding UI state.
- `TalentEditor` takes a `CoroutineScope`, the view's `contentScope`, for the `InterviewEditor` to follow the tags in.
- The form rebuilds only when the questions change, not on each keystroke.
- The additional-content section is dropped; the description serves as the introduction.
