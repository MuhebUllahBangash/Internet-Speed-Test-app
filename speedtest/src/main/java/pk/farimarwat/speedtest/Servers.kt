package pk.farimarwat.speedtest

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import org.jsoup.select.Elements
import pk.farimarwat.speedtest.models.STProvider
import pk.farimarwat.speedtest.models.STServer
import pk.farimarwat.speedtest.models.ServersResponse
import pk.farimarwat.speedtest.network.SpeedTestServices
import pk.farimarwat.speedtest.repository.SpeedTestRepo
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class Servers private constructor(builder: Builder) {
    companion object {
        val BASE_URL_SPEEDTEST = "https://www.speedtest.net/"
        val SERVERS_PREMIUM = "premium"
        val Servers_PUBLIC = "public"
    }

    private var mServersType = Servers_PUBLIC

    class Builder() {
        private var mServersType = Servers_PUBLIC

        fun setServerType(type: String) = apply {
            this.mServersType = type
        }
        fun getServerType(): String = this.mServersType
        fun build(): Servers = Servers(this)
    }

    init {
        mServersType = builder.getServerType()
    }

    fun listServers(listener: ServerStatusListener) {
        listener.onLoading()
        CoroutineScope(Dispatchers.IO).launch {
            val okHttpClient = OkHttpClient.Builder().build()
            val services = Retrofit.Builder()
                .client(okHttpClient)
                .baseUrl(BASE_URL_SPEEDTEST)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(SpeedTestServices::class.java)
            val repo = SpeedTestRepo(services)
            when (mServersType) {
                SERVERS_PREMIUM -> {
                    repo.getServersPremium()
                        .catch { ex ->
                            listener.onError(ex.message.toString())
                        }
                        .collect { response ->
                            if (response.isSuccessful) {
                                val body = response.body()?.string()
                                val doc = Jsoup.parse(body, Parser.xmlParser())
                                val client = doc.select("client")
                                val stprovider = STProvider(
                                    client.attr("isp"),
                                    client.attr("providerName"),
                                    client.attr("lat"),
                                    client.attr("lon")
                                )
                                val servers = doc.getElementsByTag("server")
                                if (servers.isNotEmpty()) {
                                    val list = getServers(servers, stprovider)
                                    val resp = ServersResponse(stprovider, list)
                                    listener.onSuccess(resp)
                                } else {
                                    listener.onError("No servers found")
                                }
                            } else {
                                listener.onError(response.message().toString())
                            }
                        }
                }
                else -> {
                    var provider: STProvider? = null
                    val differed = CoroutineScope(Dispatchers.IO).async {
                        repo.getProvider()
                            .catch {
                                provider = null
                            }
                            .collect { response ->
                                if (response.isSuccessful) {
                                    val body = response.body()?.string()
                                    val doc = Jsoup.parse(body, Parser.xmlParser())
                                    val client = doc.select("client")
                                    provider = STProvider(
                                        client.attr("isp"),
                                        client.attr("isp"),
                                        client.attr("lat"),
                                        client.attr("lon")
                                    )
                                } else {
                                    provider = null
                                }
                            }
                        provider
                    }
                    provider = differed.await()

                    repo.getServersPublic()
                        .catch { ex ->
                            listener.onError(ex.message.toString())
                        }
                        .collect { response ->
                            if (response.isSuccessful) {
                                val body = response.body()?.string()
                                val doc = Jsoup.parse(body, Parser.xmlParser())
                                val servers = doc.getElementsByTag("server")
                                if (servers.isNotEmpty()) {
                                    val list = getServers(servers, provider)
                                    val resp = ServersResponse(provider, list)
                                    listener.onSuccess(resp)
                                } else {
                                    listener.onError("No servers found")
                                }
                            } else {
                                listener.onError(response.message().toString())
                            }
                        }
                }
            }
        }
    }

    private fun getServers(servers: Elements, stProvider: STProvider?): List<STServer> {
        val list = mutableListOf<STServer>()

        for (item in servers) {
            val server = item.select("server")
            val url = server.attr("url")

            val stserver = STServer(
                url,
                server.attr("lat"),
                server.attr("lon"),
                server.attr("name"),
                server.attr("sponsor")
            )

            stProvider?.let {
                val fromLat = it.lat?.toDoubleOrNull() ?: 0.0
                val fromLon = it.lon?.toDoubleOrNull() ?: 0.0
                val toLat = stserver.lat?.toDoubleOrNull() ?: 0.0
                val toLon = stserver.lon?.toDoubleOrNull() ?: 0.0
                stserver.distance = calculateDistanceKm(fromLat, fromLon, toLat, toLon)
            }

            list.add(stserver)
        }

        return list
    }

    private fun calculateDistanceKm(
        lat1: Double, lon1: Double,
        lat2: Double, lon2: Double
    ): Int {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return (earthRadiusKm * c).toInt()
    }

    interface ServerStatusListener {
        fun onLoading()
        fun onSuccess(response: ServersResponse)
        fun onError(error: String)
    }
}

class MainFragmentViewModel : ViewModel() {

    val mSTProvider = MutableLiveData<STProvider?>()

    val mListSTServer = MutableStateFlow<ApiStatus<List<STServer>>>(
        ApiStatus.Loading
    )

    var mServers: List<STServer>? = null
    val mSTServerSelected = MutableLiveData<STServer?>()

    fun loadServers() {
        val serversbuilder = Servers.Builder().build()
        mListSTServer.value = ApiStatus.Loading

        serversbuilder.listServers(object : Servers.ServerStatusListener {
            override fun onLoading() {
                mListSTServer.value = ApiStatus.Loading
            }

            override fun onSuccess(response: ServersResponse) {
                mSTProvider.postValue(response.provider)
                response.servers?.let {
                    mServers = it
                    Handler(Looper.getMainLooper()).post {
                        mListSTServer.value = ApiStatus.Success(it)
                    }
                    Log.d("TAG", "onSuccess: $mServers")
                }
            }

            override fun onError(error: String) {
                Handler(Looper.getMainLooper()).post {
                    mListSTServer.value = ApiStatus.Error("Internet error")
                }
                Log.d("TAG", "onError: $error")
            }
        })
    }

    fun startDownload(url: String) {}
}

sealed class ApiStatus<out T> {
    object Loading : ApiStatus<Nothing>()
    data class Success<T>(val data: T) : ApiStatus<T>()
    data class Error(val message: String) : ApiStatus<Nothing>()
}