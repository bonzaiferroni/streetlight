# Listen Worker

Listen analysis froze the page for seconds at a time. It now runs in a Web Worker through `BackgroundWorker`, a utility meant to be easy to drop in wherever we expect long work. This bounty is a second look once it has sailed a few runs.

Reading: [The Expensive Main Thread](https://kciter.so/posts/the-expensive-main-thread/en/)

## Where we are

- `web/utility/BackgroundWorker.kt`:
  - `BackgroundTask<Request, Answer>(name, requests, answers, run)` is declared once, where both the page and the worker reach it.
  - `BackgroundWorker(scriptUrl).run(task, request, samples)` suspends until the answer arrives.
    - The samples are copied once and their buffer transferred.
    - Requests and answers travel as JSON.
  - `serveBackgroundTasks(tasks)` is a worker's whole `main`.
  - `bundleUrlOf(file)` finds the worker script beside `web.js`.
- The worker is the standalone `jsStandalone/listenWorker`, listed in `standalones.txt`.
- `web/model/listenTasks.kt` declares `listenAnalysisTask` and `listenDrumsTask`.
- In the model, `listenAnalysisOf` and `withDrumsOf` are the pipeline as pure functions.
- `ListenEditor.runInBackground` serves Analyze and Hear Drums.

## To look at

- **Bundle weight:** the worker bundle carries the whole model and its dependencies. Check its size, and whether a lighter entry or a shared chunk would serve.
- **The script URL:** `bundleUrlOf` scans the page's scripts for `web.js`. A known path or a webpack-emitted URL may be sturdier.
- **Classic script:** confirm webpack's runtime never touches `document` or `window` inside the worker.
- **`js("self")`:** see whether the wrappers offer a typed global for the worker scope.
- **Progress:** stages could post progress messages (key, beats, sections, chords, melody, bass) so the button can say more than "Analyzing".
- **Cancel:** leaving the editor mid-analysis should cancel the call and end the worker. Check that the editor's scope does so.
- **One worker, one task:** concurrent calls queue inside the worker. Decide whether that is enough or a pool is wanted.
- **JSON on the way back:** the analysis is small, so JSON is fine. If a task ever returns arrays, transfer them as we do the samples.
- **Other long work:** look for other main-thread hogs worth moving, such as Opus decoding, waveform peaks and the studio mix.
- **Tests:** a jsTest that runs a toy task through a real worker, if Karma can serve the worker bundle.
