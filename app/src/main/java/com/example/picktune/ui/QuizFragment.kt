package com.example.picktune.ui

import android.content.Context
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.airbnb.lottie.LottieAnimationView
import com.example.picktune.R
import com.example.picktune.api.ITunesApi
import com.example.picktune.model.Track
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import okhttp3.Call

/**
 * 聽歌猜歌名(本 App 特色):播放歌曲片段,15 秒內四選一,答越快分數越高。
 * 使用獨立的 ExoPlayer,不會影響原本的播放佇列。
 */
class QuizFragment : Fragment(R.layout.fragment_quiz) {
    private val themes = listOf(
        "華語流行" to "華語流行", "K-POP" to "kpop", "日系" to "jpop", "西洋流行" to "pop hits",
        "搖滾" to "rock"
    )
    private var call: Call? = null
    private var quizPlayer: ExoPlayer? = null
    private var timer: CountDownTimer? = null

    private var pool: List<Track> = emptyList()
    private var questions: List<Track> = emptyList()
    private var index = 0
    private var score = 0
    private var correctCount = 0
    private var secondsLeft = 0
    private var answered = true

    private lateinit var info: TextView
    private lateinit var countdown: TextView
    private lateinit var animation: LottieAnimationView
    private lateinit var startButton: Button
    private lateinit var options: List<Button>

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        info = view.findViewById(R.id.tvInfo)
        countdown = view.findViewById(R.id.tvCountdown)
        animation = view.findViewById(R.id.lottieQuiz)
        startButton = view.findViewById(R.id.btnStart)
        options = listOf(R.id.btnOption1, R.id.btnOption2, R.id.btnOption3, R.id.btnOption4)
            .map { view.findViewById<Button>(it) }
        startButton.setOnClickListener { chooseTheme() }
        reset()
    }

    /** 回到開始畫面。 */
    private fun reset() {
        info.text = "聽片段,猜歌名!\n共 $QUESTION_COUNT 題,答越快分數越高\n最高分:${bestScore()}"
        countdown.text = ""
        startButton.visibility = View.VISIBLE
        startButton.isEnabled = true
        options.forEach { it.visibility = View.GONE }
    }

    private fun chooseTheme() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("選擇主題")
            .setItems(themes.map { it.first }.toTypedArray()) { _, which -> loadSongs(themes[which].second) }
            .show()
    }

    private fun loadSongs(term: String) {
        startButton.isEnabled = false
        info.text = "準備題目中…"
        call = ITunesApi.search(term, onSuccess = { tracks ->
            if (view != null) begin(tracks)
        }, onError = { message ->
            if (view != null) {
                requireContext().toast(message)
                reset()
            }
        })
    }

    private fun begin(tracks: List<Track>) {
        // 同名歌曲只留一首,否則選項會重複
        pool = tracks.distinctBy { it.title }
        if (pool.size < 4 || isHidden || !isResumed) {
            if (pool.size < 4) requireContext().toast("歌曲數量不足,請換個主題")
            reset()
            return
        }
        (requireActivity() as MusicActivity).pauseMusic()
        questions = pool.shuffled().take(QUESTION_COUNT)
        index = 0
        score = 0
        correctCount = 0
        startButton.visibility = View.GONE
        options.forEach { it.visibility = View.VISIBLE }

        val audio = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build()
        quizPlayer = ExoPlayer.Builder(requireContext()).setAudioAttributes(audio, true).build().apply {
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying) {
                        animation.resumeAnimation()
                        // 等歌曲真的開始播放才倒數,網路慢也公平
                        if (!answered && timer == null) startTimer()
                    } else {
                        animation.pauseAnimation()
                    }
                }

                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    context?.toast("歌曲載入失敗,遊戲結束")
                    stopGame()
                }
            })
        }
        showQuestion()
    }

    private fun showQuestion() {
        val answer = questions[index]
        answered = false
        info.text = "第 ${index + 1} / ${questions.size} 題    得分 $score"
        countdown.text = "…"

        // 從其他歌隨機挑三首當錯誤選項,再和答案一起打亂
        val choices = (pool.filter { it.id != answer.id }.shuffled().take(3) + answer).shuffled()
        options.forEachIndexed { i, button ->
            button.text = choices[i].title
            button.isEnabled = true
            paint(button, R.color.surface)
            button.setOnClickListener { check(choices[i], button, choices) }
        }
        quizPlayer?.run {
            setMediaItem(MediaItem.fromUri(answer.previewUrl))
            prepare()
            play()
        }
    }

    private fun startTimer() {
        secondsLeft = SECONDS
        countdown.text = secondsLeft.toString()
        timer = object : CountDownTimer(SECONDS * 1000L, 200) {
            override fun onTick(millisUntilFinished: Long) {
                secondsLeft = ((millisUntilFinished + 999) / 1000).toInt()
                countdown.text = secondsLeft.toString()
            }

            override fun onFinish() {
                secondsLeft = 0
                countdown.text = "時間到"
                check(null, null, emptyList())
            }
        }.start()
    }

    /** choice 為 null 代表時間到。 */
    private fun check(choice: Track?, button: Button?, choices: List<Track>) {
        if (answered) return
        answered = true
        // 還沒開始倒數就作答,視為剩下全部秒數
        if (timer == null) secondsLeft = SECONDS
        timer?.cancel()
        timer = null

        val answer = questions[index]
        if (choice?.id == answer.id) {
            correctCount++
            score += 50 + secondsLeft * 5
        } else {
            button?.let { paint(it, R.color.wrong) }
        }
        options.firstOrNull { it.text.toString() == answer.title }?.let { paint(it, R.color.correct) }
        options.forEach { it.isEnabled = false }
        info.text = "${answer.artist} -《${answer.title}》\n得分 $score"

        view?.postDelayed(nextQuestion, 2000)
    }

    private val nextQuestion = Runnable {
        if (view == null || quizPlayer == null) return@Runnable
        index++
        if (index < questions.size) showQuestion() else finishGame()
    }

    private fun finishGame() {
        val newRecord = score > bestScore()
        if (newRecord) {
            prefs().edit().putInt("best", score).apply()
        }
        val message = "答對 $correctCount / ${questions.size} 題\n得分 $score" + if (newRecord) "\n新紀錄!" else ""
        stopGame()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("遊戲結束")
            .setMessage(message)
            .setPositiveButton("好", null)
            .show()
    }

    private fun stopGame() {
        answered = true
        timer?.cancel()
        timer = null
        view?.removeCallbacks(nextQuestion)
        quizPlayer?.release()
        quizPlayer = null
        if (view != null) {
            animation.pauseAnimation()
            reset()
        }
    }

    private fun paint(button: Button, color: Int) {
        button.backgroundTintList = ContextCompat.getColorStateList(requireContext(), color)
    }

    private fun prefs() = requireContext().getSharedPreferences("quiz", Context.MODE_PRIVATE)
    private fun bestScore() = prefs().getInt("best", 0)

    override fun onHiddenChanged(hidden: Boolean) {
        if (hidden && quizPlayer != null) stopGame()
    }

    override fun onPause() {
        if (quizPlayer != null) stopGame()
        super.onPause()
    }

    override fun onDestroyView() {
        call?.cancel()
        super.onDestroyView()
    }

    companion object {
        private const val QUESTION_COUNT = 5
        private const val SECONDS = 15
    }
}
