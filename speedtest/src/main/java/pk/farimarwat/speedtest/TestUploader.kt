package pk.farimarwat.speedtest

import android.annotation.SuppressLint
import android.util.Log
import kotlinx.coroutines.*
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.cert.X509Certificate
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.*

class TestUploader constructor(builder: Builder) {
    companion object {
        private const val THREADS_COUNT_DEFAULT = 4
        private const val THREADS_COUNT_MAX = 8
        private const val TIME_OUT_DEFAULT = 10
        private const val FALLBACK_UPLOAD_URL = "https://speed.cloudflare.com/__up"
        var THREAD_SINGLE = 1
        var THREAD_MULTIPLE = 2
    }

    private val mUploadedBytes = AtomicLong(0)
    private val mSuccessfulRequests = AtomicInteger(0)
    private val mActiveCalls = CopyOnWriteArrayList<Call>()

    @Volatile
    private var mShouldStop = false

    @Volatile
    private var mIsTestRunning = false

    @Volatile
    private var mActiveUrl: String

    private var mStartTime: Long = 0
    private var mEndTime: Long = 0

    @Volatile
    private var mUploadElapsedTime: Double = 0.0

    @Volatile
    private var mInstantUploadRate: Double = 0.0
    private var mFinalUploadRate: Double = 0.0
    private var mTimeOut = TIME_OUT_DEFAULT
    private var mListener: TestUploadListener? = null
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
            .connectTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    class Builder(val url: String) {
        private var mTimeOut = TIME_OUT_DEFAULT
        private var mListener: TestUploadListener? = null
        private var mThreadCount = THREADS_COUNT_DEFAULT

        fun setTimeOUt(timeout: Int) = apply { this.mTimeOut = timeout }
        fun getTimeout(): Int = this.mTimeOut

        fun addListener(listener: TestUploadListener) = apply {
            mListener = listener
        }

        fun getListener(): TestUploadListener? = this.mListener

        fun setThreadsCount(count: Int) = apply {
            when (count) {
                THREAD_SINGLE -> mThreadCount = 1
                THREAD_MULTIPLE -> mThreadCount = THREADS_COUNT_DEFAULT
                else -> mThreadCount = THREADS_COUNT_MAX
            }
        }

        fun getThreadsCount() = mThreadCount
        fun build(): TestUploader = TestUploader(this)
    }

    init {
        this.mTimeOut = builder.getTimeout()
        this.mListener = builder.getListener()
        this.mActiveUrl = builder.url
        this.mThreadCount = builder.getThreadsCount()
    }

    fun start() {
        mShouldStop = false
        if (mIsTestRunning) return

        val exp = CoroutineExceptionHandler { _, throwable ->
            Log.e("UPLOAD_DEBUG", "Coroutine error: ${throwable.message}")
            stop()
            mListener?.onError(throwable.message ?: "Upload failed")
        }

        mMainJob = CoroutineScope(Dispatchers.IO + exp).launch {
            mIsTestRunning = true
            mUploadedBytes.set(0)
            mSuccessfulRequests.set(0)
            mInstantUploadRate = 0.0
            mUploadElapsedTime = 0.0

            mStartTime = System.currentTimeMillis()
            mListener?.onStart()

            val workerJobs = mutableListOf<Job>()
            for (i in 1..mThreadCount) {
                workerJobs.add(launchUploadWorker())
            }

            while (!mShouldStop) {
                delay(150)
                mEndTime = System.currentTimeMillis()
                mUploadElapsedTime = (mEndTime - mStartTime) / 1000.0
                if (mUploadElapsedTime > 0.05) {
                    setInstantUploadRate(mUploadedBytes.get(), mUploadElapsedTime)
                }
                mListener?.onProgress(mInstantUploadRate, mUploadElapsedTime)
                if (mUploadElapsedTime >= mTimeOut || mShouldStop) {
                    break
                }
            }

            mShouldStop = true
            cancelAllActiveCalls()
            workerJobs.forEach { it.cancel() }

            mEndTime = System.currentTimeMillis()
            mUploadElapsedTime = ((mEndTime - mStartTime) / 1000.0).coerceAtLeast(0.1)
            val totalBytes = mUploadedBytes.get()
            mFinalUploadRate = roundNow(((totalBytes * 8.0) / (1000.0 * 1000.0)) / mUploadElapsedTime, 2)

            Log.d("UPLOAD_DEBUG", "Upload Finished -> Rate: $mFinalUploadRate Mbps, Bytes: $totalBytes")
            mIsTestRunning = false
            mListener?.onFinished(
                mFinalUploadRate,
                (totalBytes / 1000).toInt(),
                mUploadElapsedTime
            )
        }
    }

    private fun launchUploadWorker(): Job {
        return CoroutineScope(Dispatchers.IO).launch {
            // Start small (32KB) so even slow connections succeed fast, then ramp up up to 512KB
            var chunkSize = 32 * 1024

            while (isActive && !mShouldStop) {
                val elapsed = (System.currentTimeMillis() - mStartTime) / 1000.0
                if (elapsed >= mTimeOut) break

                val targetUrl = mActiveUrl
                val body = createPayloadRequestBody(chunkSize)

                val request = Request.Builder()
                    .url(targetUrl)
                    .header("User-Agent", "Mozilla/5.0 (Android; Mobile)")
                    .post(body)
                    .build()

                val reqStart = System.currentTimeMillis()
                val call = mOkHttpClient.newCall(request)
                mActiveCalls.add(call)

                try {
                    call.execute().use { response ->
                        val code = response.code
                        if (response.isSuccessful || code in 300..308) {
                            mSuccessfulRequests.incrementAndGet()
                            mUploadedBytes.addAndGet(chunkSize.toLong())

                            val reqDuration = System.currentTimeMillis() - reqStart
                            val totalElapsed = (System.currentTimeMillis() - mStartTime) / 1000.0
                            if (totalElapsed > 0.05) {
                                setInstantUploadRate(mUploadedBytes.get(), totalElapsed)
                            }

                            // Adaptive ramp-up for fast networks
                            if (reqDuration < 350 && chunkSize < 512 * 1024) {
                                chunkSize *= 2
                            }
                        } else {
                            Log.e("UPLOAD_DEBUG", "HTTP $code on $targetUrl")
                            if (mSuccessfulRequests.get() == 0 && targetUrl != FALLBACK_UPLOAD_URL) {
                                mActiveUrl = FALLBACK_UPLOAD_URL
                                Log.d("UPLOAD_DEBUG", "Switching to fallback upload endpoint")
                            } else {
                                delay(150)
                            }
                        }
                    }
                } catch (e: Exception) {
                    if (!mShouldStop) {
                        Log.e("UPLOAD_DEBUG", "Upload error on $targetUrl: ${e.message}")
                        if (mSuccessfulRequests.get() == 0 && targetUrl != FALLBACK_UPLOAD_URL) {
                            mActiveUrl = FALLBACK_UPLOAD_URL
                            Log.d("UPLOAD_DEBUG", "Switching to fallback upload endpoint")
                        } else {
                            delay(150)
                        }
                    }
                } finally {
                    mActiveCalls.remove(call)
                }
            }
        }
    }

    private fun createPayloadRequestBody(sizeInBytes: Int): RequestBody {
        val mediaType = "application/x-www-form-urlencoded".toMediaType()
        val prefix = "content1=".toByteArray()
        val payload = ByteArray(sizeInBytes) { '0'.code.toByte() }
        System.arraycopy(prefix, 0, payload, 0, minOf(prefix.size, payload.size))

        return object : RequestBody() {
            override fun contentType() = mediaType
            override fun contentLength(): Long = payload.size.toLong()
            override fun writeTo(sink: BufferedSink) {
                val step = 16 * 1024
                var offset = 0
                while (offset < payload.size && !mShouldStop) {
                    val count = minOf(step, payload.size - offset)
                    sink.write(payload, offset, count)
                    offset += count
                }
            }
        }
    }

    private fun setInstantUploadRate(uploadedBytes: Long, elapsedTime: Double) {
        mInstantUploadRate = if (uploadedBytes > 0 && elapsedTime > 0.0) {
            roundNow(((uploadedBytes * 8.0) / (1000.0 * 1000.0)) / elapsedTime, 2)
        } else {
            0.0
        }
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

    private fun cancelAllActiveCalls() {
        mActiveCalls.forEach { call ->
            try {
                call.cancel()
            } catch (_: Exception) {
            }
        }
        mActiveCalls.clear()
    }

    fun addListener(listener: TestUploadListener) {
        mListener = listener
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

    interface TestUploadListener {
        fun onStart()
        fun onProgress(progress: Double, elapsedTimeMillis: Double)
        fun onFinished(finalprogress: Double, datausedinkb: Int, elapsedTimeMillis: Double)
        fun onError(msg: String)
    }
}