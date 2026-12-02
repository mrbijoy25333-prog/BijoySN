package com.bijoy.smartwifi

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.telephony.TelephonyManager
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var etPhone: EditText
    private lateinit var btnVerify: Button
    private lateinit var tvStatus: TextView
    private lateinit var progressBar: ProgressBar

    private val SERVER_URL = "https://wifi.bsnbd02.net/api"
    private val PERMISSION_CODE = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etPhone = findViewById(R.id.etPhone)
        btnVerify = findViewById(R.id.btnVerify)
        tvStatus = findViewById(R.id.tvStatus)
        progressBar = findViewById(R.id.progressBar)

        checkAndRequestPermissions()

        SmsReceiver.onOtpReceived = { autoOtp ->
            runOnUiThread {
                tvStatus.text = "Bijoy Smart Network: সিম যাচাই সফল! সার্ভার লগইন হচ্ছে..."
                verifyOtpWithServer(etPhone.text.toString().trim(), autoOtp)
            }
        }

        btnVerify.setOnClickListener {
            val phone = etPhone.text.toString().trim()
            if (phone.length != 11 || !phone.startsWith("01")) {
                Toast.makeText(this, "সঠিক ১১ সংখ্যার মোবাইল নম্বর দিন", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (!isSimCardReady()) {
                tvStatus.text = "ত্রুটি: এই ফোনে কোনো সচল সিম কার্ড পাওয়া যায়নি!"
                return@setOnClickListener
            }

            sendOtpRequest(phone)
        }
    }

    private fun isSimCardReady(): Boolean {
        val tm = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        return tm.simState == TelephonyManager.SIM_STATE_READY
    }

    @SuppressLint("HardwareIds")
    private fun getUniqueDeviceId(): String {
        return Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown_device"
    }

    private fun sendOtpRequest(phone: String) {
        progressBar.visibility = View.VISIBLE
        btnVerify.isEnabled = false
        tvStatus.text = "Bijoy Smart Network-এ সিম যাচাইয়ের সিগন্যাল পাঠানো হচ্ছে..."

        thread {
            try {
                val url = URL("$SERVER_URL/send_app_otp.php")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                conn.doOutput = true

                val postData = "phone=$phone&device_id=${getUniqueDeviceId()}"
                OutputStreamWriter(conn.outputStream).use { it.write(postData) }

                val response = conn.inputStream.bufferedReader().readText()
                val json = JSONObject(response)

                runOnUiThread {
                    if (json.optString("status") == "sent") {
                        tvStatus.text = "SMS-এর জন্য অপেক্ষা করা হচ্ছে... BijoySN অটোমেটিক পড়ে নেবে"
                    } else {
                        progressBar.visibility = View.GONE
                        btnVerify.isEnabled = true
                        tvStatus.text = json.optString("message", "সমস্যা হয়েছে, আবার চেষ্টা করুন")
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    progressBar.visibility = View.GONE
                    btnVerify.isEnabled = true
                    tvStatus.text = "সার্ভার সংযোগ ব্যর্থ হয়েছে: ${e.message}"
                }
            }
        }
    }

    private fun verifyOtpWithServer(phone: String, otp: String) {
        thread {
            try {
                val url = URL("$SERVER_URL/verify_app_otp.php")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                conn.doOutput = true

                val postData = "phone=$phone&otp=$otp&device_id=${getUniqueDeviceId()}"
                OutputStreamWriter(conn.outputStream).use { it.write(postData) }

                val response = conn.inputStream.bufferedReader().readText()
                val json = JSONObject(response)

                runOnUiThread {
                    progressBar.visibility = View.GONE
                    btnVerify.isEnabled = true
                    if (json.optString("status") == "verified") {
                        tvStatus.text = "Bijoy Smart Network-এ সফলভাবে ভেরিফাই হয়েছে! ডিভাইস লক করা হয়েছে।"
                    } else {
                        tvStatus.text = json.optString("message", "ভেরিফিকেশন ব্যর্থ হয়েছে")
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    progressBar.visibility = View.GONE
                    btnVerify.isEnabled = true
                    tvStatus.text = "ভেরিফিকেশন ত্রুটি: ${e.message}"
                }
            }
        }
    }

    private fun checkAndRequestPermissions() {
        val permissions = arrayOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_SMS
        )
        val needed = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (needed.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, needed.toTypedArray(), PERMISSION_CODE)
        }
    }
}
