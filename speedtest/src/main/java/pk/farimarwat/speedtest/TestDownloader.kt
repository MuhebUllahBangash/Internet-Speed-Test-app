package pk.farimarwat.speedtest

import android.annotation.SuppressLint
import android.util.Log
import kotlinx.coroutines.*
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.cert.X509Certificate
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.*

class TestDownloader constructor(builder: Builder) {
    companion object {
        private const val THREADS_COUNT_DEFAULT = 4
        private const val TIME_OUT_DEFAULT = 10
        private const val FALLBACK_DOWNLOAD_URL = "https://speed.cloudflare.com/__down?bytes=25000000"
        var THREAD_SINGLE = 1
        var THREAD_MULTIPLE = 2
    }

    private val mDownloadedByte = AtomicLong(0)
    private val mActiveCalls = CopyOnWriteArrayList<Call>()

    @Volatile
    private var mShouldStop = false

    @Volatile
    private var mIsTestRunning = false

    private var mStartTime: Long = 0
    private var mEndTime: Long = 0

    @Volatile
    private var mDownloadElapsedTime: Double = 0.0
    private var mFinalDownloadRate: Double = 0.0

    @Volatile
    private var mInstantDownloadRate: Double = 0.0
    private var mTimeout = TIME_OUT_DEFAULT
    private var mUrl: String
    private var mListener: TestDownloadListener? = null
    private var mThreadCount = THREADS_COUNT_DEFAULT
    private var mMainJob: Job? = null

    private val mOkHttpClient: OkHttpClient by lazy {
        val trustAllCerts = arrayOf<TrustManager>(
            @SuppressLint("CustomX509TrustManager")
            object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<X509Certificate>?, authType: String?) {}
                override fun checkServerTrusted(chain: Array<X509Certificate>?, authType: String?) {}
                override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
            }
        )
        val sslContext = SSLContext.getInstance("SSL")
        sslContext.init(null, trustAllCerts, java.security.SecureRandom())

        OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, trustAllCerts[0] as X509TrustManager)
            .hostnameVerifier { _, _ -> true }
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(mTimeout.toLong(), TimeUnit.SECONDS)
            .readTimeout(mTimeout.toLong(), TimeUnit.SECONDS)
            .build()
    }

    class Builder(val url: String) {
        private var mTimeOut = TIME_OUT_DEFAULT
        private var mListener: TestDownloadListener? = null
        private var mThreadCount = THREADS_COUNT_DEFAULT

        fun setTimeOUt(timeout: Int) = apply { this.mTimeOut = timeout }
        fun getTimeout(): Int = this.mTimeOut

        fun addListener(listener: TestDownloadListener) = apply {
            mListener = listener
        }

        fun getListener(): TestDownloadListener? = this.mListener

        fun setThreadsCount(count: Int) = apply {
            mThreadCount = when (count) {
                THREAD_SINGLE -> 1
                THREAD_MULTIPLE -> THREADS_COUNT_DEFAULT
                else -> THREADS_COUNT_DEFAULT
            }
        }

        fun getThreadsCount() = mThreadCount
        fun build(): TestDownloader = TestDownloader(this)
    }

    init {
        this.mTimeout = builder.getTimeout()
        this.mListener = builder.getListener()
        this.mUrl = builder.url
        this.mThreadCount = builder.getThreadsCount()
    }

    fun start() {
        mShouldStop = false
        if (!mIsTestRunning) {
            val exp = CoroutineExceptionHandler { _, throwable ->
                stop()
                throwable.message?.let {
                    mListener?.onError(it)
                }
            }
            mMainJob = CoroutineScope(Dispatchers.IO + exp).launch {
                mIsTestRunning = true
                mListener?.onStart()
                mDownloadedByte.set(0)
                mInstantDownloadRate = 0.0
                mDownloadElapsedTime = 0.0

                mStartTime = System.currentTimeMillis()
                val jobs = mutableListOf<Job>()
                for (i in 1..mThreadCount) {
                    jobs.add(task())
                }

                while (!mShouldStop) {
                    delay(120)
                    mEndTime = System.currentTimeMillis()
                    mDownloadElapsedTime = (mEndTime - mStartTime) / 1000.0
                    mListener?.onProgress(getInstantDownloadRate(), mDownloadElapsedTime)
                    if (mDownloadElapsedTime >= mTimeout || mShouldStop) {
                        break
                    }
                }

                mShouldStop = true
                cancelAllActiveCalls()
                jobs.forEach { it.cancel() }

                mEndTime = System.currentTimeMillis()
                mDownloadElapsedTime = ((mEndTime - mStartTime) / 1000.0).coerceAtLeast(0.1)
                val totalBytes = mDownloadedByte.get()
                mFinalDownloadRate =
                    roundNow(((totalBytes * 8.0) / (1000.0 * 1000.0)) / mDownloadElapsedTime, 2)
                mIsTestRunning = false
                mListener?.onFinished(
                    mFinalDownloadRate,
                    (totalBytes / 1000).toInt(),
                    mDownloadElapsedTime
                )
            }
        }
    }

    private fun task(): Job {
        return CoroutineScope(Dispatchers.IO).launch {
            val fileUrls = listOf(
                "${getUrl()}random4000x4000.jpg",
                "${getUrl()}random3000x3000.jpg",
                "${getUrl()}random2000x2000.jpg",
                "${getUrl()}random1000x1000.jpg",
                FALLBACK_DOWNLOAD_URL
            )

            outerloop@ for (link in fileUrls) {
                if (mShouldStop || mDownloadElapsedTime >= mTimeout) break@outerloop

                val request = Request.Builder()
                    .url(link)
                    .header("User-Agent", "Mozilla/5.0 (Android; Mobile)")
                    .build()

                val call = mOkHttpClient.newCall(request)
                mActiveCalls.add(call)

                try {
                    call.execute().use { response ->
                        val code = response.code
                        if (!response.isSuccessful && code !in 300..308) {
                            Log.e("DOWNLOAD_DEBUG", "HTTP Error Code: $code on $link")
                            return@use
                        }

                        val inputStream = response.body?.byteStream() ?: return@use
                        val buffer = ByteArray(10240)
                        var len: Int

                        while (inputStream.read(buffer).also { len = it } != -1) {
                            if (mShouldStop || mDownloadElapsedTime >= mTimeout) {
                                break
                            }
                            mDownloadedByte.addAndGet(len.toLong())
                            val currentElapsed = (System.currentTimeMillis() - mStartTime) / 1000.0
                            setInstantDownloadRate(mDownloadedByte.get(), currentElapsed)
                        }
                    }
                } catch (e: Exception) {
                    if (!mShouldStop) {
                        Log.e("DOWNLOAD_DEBUG", "Download error on $link", e)
                    }
                } finally {
                    mActiveCalls.remove(call)
                }
            }
        }
    }

    private fun cancelAllActiveCalls() {
        mActiveCalls.forEach { call ->
            try {
                call.cancel()
            } catch (_: Exception) {
            }
        }
        mActiveCalls.clear()
    }

    private fun getInstantDownloadRate(): Double = mInstantDownloadRate

    private fun getUrl(): String = this.mUrl

    private fun setInstantDownloadRate(downloadedbyte: Long, elapsedtime: Double) {
        if (downloadedbyte > 0 && elapsedtime > 0.05) {
            mInstantDownloadRate =
                roundNow((((downloadedbyte * 8.0) / (1000.0 * 1000.0)) / elapsedtime), 2)
        } else {
            mInstantDownloadRate = 0.0
        }
    }

    fun removeListener() {
        mListener = null
    }

    fun stop() {
        mShouldStop = true
        mIsTestRunning = false
        cancelAllActiveCalls()
        mMainJob?.cancel()
    }

    private fun roundNow(value: Double, places: Int): Double {
        require(places >= 0)
        return try {
            if (value.isNaN() || value.isInfinite()) 0.0
            else BigDecimal(value).setScale(places, RoundingMode.HALF_UP).toDouble()
        } catch (ex: Exception) {
            0.0
        }
    }

    interface TestDownloadListener {
        fun onStart()
        fun onProgress(progress: Double, elapsedTimeMillis: Double)
        fun onFinished(finalprogress: Double, datausedinkb: Int, elapsedTimeMillis: Double)
        fun onError(msg: String)
    }
}