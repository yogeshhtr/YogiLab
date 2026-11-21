# Yogi Lab 🧪

<img src="icon_preview.png" width="120" align="right" />

**You are the experiment.** Yogi Lab turns your phone into a personal science lab. Each day a 90-second test measures
your body and brain. You tag your life (sleep, tea, screens, exercise…), and statistics then show what *really* changes
your performance. To prove a cause, run a **randomized trial on yourself**, the same method medicine uses, but
for one person.

No account, no internet, no ads. All data stays on the phone, and you can export it as CSV.

## 🧪 The 90-second daily test
| Test | What it measures | How |
|---|---|---|
| ⚡ Reaction | how fast your brain reacts | 5 tries; the screen turns green after a random 1.5–4 s and you tap. The result is the median, timed from the touch event's own hardware timestamp. Taps under 100 ms count as guesses |
| 👆 Tap speed | motor speed and rhythm | one finger, 10 s; taps per second plus rhythm steadiness (coefficient of variation of the gaps) |
| ✋ Steadiness | hand tremor | arm out straight for 10 s. The accelerometer signal has gravity and slow drift filtered out, and the RMS of what's left is reported in milli-g. A live dot shows your shake |
| 🧠 Memory | working memory span | a 3×3 grid lights up in sequence and you repeat it. The sequence grows each round, and two mistakes end the test |
| 🎯 Focus | attention control (Stroop effect) | tap the **ink** colour, not the word. 20 s; the score is correct answers per minute minus mistakes |

Each result becomes 0–100 points, and their average is your **Body & Brain Index**. "vs normal" compares today with
the average of your previous 14 measured days.

## 💡 Insights (unlocks after 7 days)
* **What moves your score**: for each life tag (and for sleeping 7 hours or more), your average with vs without it.
  A **Welch t-test** says whether the difference is very likely real, probably real, maybe, or nothing clear.
* **Sleep and you**: the Pearson correlation between sleep hours and your score.
* **When you are sharpest**: morning, afternoon or evening, and your best weekday.

## 🔬 Experiments: randomized trials on yourself
Choose what to test, such as screens off before bed, morning tea, evening exercise, meditation, water, early dinner or
a morning walk. You can also design your own.
* The app builds a **balanced random plan**: half "do it" (B) days and half normal (A) days, in random order, never
  more than 3 of the same in a row.
* Future days stay hidden, so you can't plan around them.
* Each day's effect is measured by **the next morning's test**.
* The result shows A vs B bars, the difference in points, a t-test verdict, and the change in each ability.

Because chance picks the days, not your mood or the weather, the result shows cause and not just correlation.

## 📈 Trends and more
* 30-day charts for the index and each ability, with your average line, best result and 7-day average.
* A morning reminder, which also tells you whether today is an A or B day.
* Custom life tags, streaks, and **export everything as CSV**.

## Building
Put this folder in its own GitHub repository. **Actions** then builds **YogiLab.apk** and publishes it as Release `vNN`.
Package `com.yogi.lab`; it installs next to your other Yogi apps. Kotlin, Android 5.0+, only AndroidX core and
appcompat.
