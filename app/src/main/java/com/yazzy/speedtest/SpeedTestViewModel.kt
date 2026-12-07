package com.yazzy.speedtest

import android.app.Application
import android.util.Log
import androidx.lifecycle.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import pk.farimarwat.speedtest.Ping
import pk.farimarwat.speedtest.TestDownloader
import pk.farimarwat.speedtest.TestUploader
import pk.farimarwat.speedtest.models.ServersResponse

class SpeedTestViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val dao = db.speedTestDao()

    private val _servers = MutableLiveData<ServersResponse>()
    val servers: LiveData<ServersResponse> = _servers
    val downloadSpeed = MutableLiveData<Double>()
    val uploadSpeed = MutableLiveData<Double>()
    val ping = MutableLiveData<Int>()
    val jitter = MutableLiveData<Int>()
    val status = MutableLiveData<String>()

    private val _isTesting = MutableLiveData<Boolean>(false)
    val isTesting: LiveData<Boolean> = _isTesting

    private var downloader: TestDownloader? = null
    private var uploader: TestUploader? = null
    private var pings: Ping? = null

    private val _uploadCompleted = MutableLiveData<Boolean>()
    val uploadCompleted: LiveData<Boolean> = _uploadCompleted
    val historyResults: LiveData<List<SpeedTestResult>> = dao.getAllResults().asLiveData()

    @Volatile
    private var lastDownloadSpeed = 0.0
    @Volatile
    private var lastUploadSpeed = 0.0
    @Volatile
    private var lastPing = 0
    @Volatile
    private var lastJitter = 0

    // 1. FLOW START: Sabse pehle Download shuru hoga
    fun startDownload(url: String) {
        Log.d("DOWNLOAD_DEBUG", "Original Speedtest URL: $url")
        _isTesting.postValue(true)
        resetData()
        actualStartDownload(url)
    }

    // 2. DOWNLOAD STEP
    private fun actualStartDownload(url: String) {
        val downloaderUrl = try {
            val lastSlash = url.lastIndexOf("/")
            if (lastSlash != -1) {
                url.substring(0, lastSlash + 1)
            } else {
                "$url/"
            }
        } catch (e: Exception) {
            url
        }

        Log.d("DOWNLOAD_DEBUG", "Cleaned Folder URL for Downloader: $downloaderUrl")

        downloader = TestDownloader.Builder(downloaderUrl)
            .addListener(object : TestDownloader.TestDownloadListener {
                override fun onStart() {
                    status.postValue("Testing Download...")
                }

                override fun onProgress(progress: Double, elapsedTimeMillis: Double) {
                    lastDownloadSpeed = progress
                    downloadSpeed.postValue(progress)
                }

                override fun onFinished(
                    finalprogress: Double,
                    datausedinkb: Int,
                    elapsedTimeMillis: Double
                ) {
                    lastDownloadSpeed = finalprogress
                    downloadSpeed.postValue(finalprogress)
                    status.postValue("Download Finished")
                    startPings(url)
                }

                override fun onError(msg: String) {
                    Log.e("DOWNLOAD_DEBUG", "Download Error = $msg")
                    status.postValue("Testing Ping...")
                    startPings(url)
                }
            })
            .build()

        downloader?.start()
    }

    // 3. PING STEP
    fun startPings(url: String) {
        status.postValue("Testing Ping...")
        Log.d("PING_DEBUG", "Ping sequence started")

        pings = Ping.Builder("https://www.google.com")
            .setCount(5)
            .setListener(object : Ping.PingListener {
                override fun onStarted() {
                    Log.d("PING_DEBUG", "Ping started successfully")
                }

                override fun onError(error: String) {
                    Log.e("PING_DEBUG", "Ping failed: $error")
                    lastPing = 0
                    lastJitter = 0
                    ping.postValue(0)
                    jitter.postValue(0)
                    startUpload(url)
                }

                override fun onInstantRtt(instantRtt: Double) {}

                override fun onAvgRtt(avgRtt: Double) {
                    lastPing = avgRtt.toInt()
                    ping.postValue(lastPing)
                }

                override fun onFinished(finalJitter: Int, finalUrl: String) {
                    Log.d("PING_DEBUG", "Ping Finished. Jitter: $finalJitter")
                    lastJitter = finalJitter
                    jitter.postValue(finalJitter)
                    startUpload(url)
                }
            })
            .build()

        pings?.start()
    }

    // 4. UPLOAD STEP
    fun startUpload(url: String) {
        val uploadUrl = if (url.isBlank()) "https://speed.cloudflare.com/__up" else url
        Log.d("UPLOAD_DEBUG", "Starting upload to URL = '$uploadUrl'")

        uploader = TestUploader.Builder(uploadUrl)
            .addListener(object : TestUploader.TestUploadListener {
                override fun onStart() {
                    status.postValue("Testing Upload...")
                    uploadSpeed.postValue(0.0)
                }

                override fun onProgress(progress: Double, elapsedTimeMillis: Double) {
                    lastUploadSpeed = progress
                    uploadSpeed.postValue(progress)
                }

                override fun onFinished(
                    finalprogress: Double,
                    datausedinkb: Int,
                    elapsedTimeMillis: Double
                ) {
                    lastUploadSpeed = finalprogress
                    uploadSpeed.postValue(finalprogress)
                    status.postValue("Upload Finished")
                    finishAndSaveTest()
                }

                override fun onError(msg: String) {
                    Log.e("UPLOAD_DEBUG", "Upload Error = $msg")
                    finishAndSaveTest()
                }
            })
            .build()

        uploader?.start()
    }

    private fun finishAndSaveTest() {
        try {
            downloader?.stop()
            downloader?.removeListener()
            downloader = null

            uploader?.stop()
            uploader?.removeListener()
            uploader = null

            pings?.stop()
            pings?.removeListener()
            pings = null
        } catch (e: Exception) {
            Log.e("DOWNLOAD_DEBUG", "Cleanup exception: ${e.message}")
        }

        viewModelScope.launch(Dispatchers.Main) {
            downloadSpeed.value = lastDownloadSpeed
            uploadSpeed.value = lastUploadSpeed
            ping.value = lastPing
            jitter.value = lastJitter
            status.value = "Test Completed"

            val result = SpeedTestResult(
                downloadSpeed = lastDownloadSpeed,
                uploadSpeed = lastUploadSpeed,
                ping = lastPing,
                jitter = lastJitter
            )
            dao.insert(result)

            _uploadCompleted.value = true
            _isTesting.value = false
        }
    }

    fun resetUploadEvent() {
        _uploadCompleted.value = false
    }

    fun deleteResult(result: SpeedTestResult) {
        viewModelScope.launch {
            dao.delete(result)
        }
    }

    fun deleteAllResults() {
        viewModelScope.launch {
            dao.deleteAll()
        }
    }

    fun stopTest() {
        downloader?.stop()
        downloader?.removeListener()
        downloader = null

        uploader?.stop()
        uploader?.removeListener()
        uploader = null

        pings?.stop()
        pings?.removeListener()
        pings = null

        _isTesting.postValue(false)
        resetData()
    }

    fun resetData() {
        lastDownloadSpeed = 0.0
        lastUploadSpeed = 0.0
        lastPing = 0
        lastJitter = 0
        downloadSpeed.postValue(0.0)
        uploadSpeed.postValue(0.0)
        ping.postValue(0)
        jitter.postValue(0)
        status.postValue("")
        _uploadCompleted.postValue(false)
    }
}