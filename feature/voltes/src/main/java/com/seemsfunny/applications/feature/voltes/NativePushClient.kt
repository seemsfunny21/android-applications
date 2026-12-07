package com.seemsfunny.applications.feature.voltes

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.google.firebase.messaging.FirebaseMessaging
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object NativePushClient {
 private const val PREFS="native-push-secure"
 private const val DEVICE_ID="device-id"
 private const val DEVICE_TOKEN="device-token"
 private const val PUSH_ENABLED="push-enabled"
 private const val KEY_ALIAS="seemsfunny.native.push.v1"
 private const val ENDPOINT="https://zrbmsziipzabnniqcpav.supabase.co/functions/v1/voltes-fcm"
 private val executor=Executors.newSingleThreadExecutor()

 fun isEnabled(context:Context)=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getBoolean(PUSH_ENABLED,true)
 fun setEnabled(context:Context,enabled:Boolean){
  context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().putBoolean(PUSH_ENABLED,enabled).apply()
  if(enabled) refreshToken(context) else executor.execute { runCatching { post(context,"disable") } }
 }
 fun refreshToken(context:Context){
  if(!isEnabled(context))return
  try { FirebaseMessaging.getInstance().token.addOnSuccessListener { token->
   if(token.isNotBlank()) executor.execute { runCatching { register(context,token) } }
  }} catch(_:Exception) { }
 }
 fun register(context:Context,fcmToken:String){
  if(!isEnabled(context))return
  val (id,token)=credentials(context)
  post(JSONObject().put("action","register").put("deviceId",id).put("token",token).put("fcmToken",fcmToken))
 }
 fun status(context:Context)=post(context,"status")
 fun test(context:Context)=post(context,"test")
 fun setAdminAlerts(context:Context,adminToken:String,enabled:Boolean):JSONObject{
  val (id,token)=credentials(context)
  return post(JSONObject().put("action","adminAlerts").put("deviceId",id).put("token",token).put("adminToken",adminToken).put("enabled",enabled))
 }
 private fun key():SecretKey{
  val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
  (store.getKey(KEY_ALIAS,null) as? SecretKey)?.let{return it}
  val gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore")
  gen.init(KeyGenParameterSpec.Builder(KEY_ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
   .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
   .setRandomizedEncryptionRequired(true).build())
  return gen.generateKey()
 }
 private fun save(context:Context,name:String,value:String){
  val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key())
  val packed=Base64.encodeToString(cipher.iv,Base64.NO_WRAP)+":"+Base64.encodeToString(cipher.doFinal(value.toByteArray(Charsets.UTF_8)),Base64.NO_WRAP)
  check(context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().putString(name,packed).commit())
 }
 private fun read(context:Context,name:String):String?{
  val packed=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getString(name,null)?:return null
  return try{
   val p=packed.split(":",limit=2);require(p.size==2)
   val cipher=Cipher.getInstance("AES/GCM/NoPadding")
   cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(p[0],Base64.NO_WRAP)))
   String(cipher.doFinal(Base64.decode(p[1],Base64.NO_WRAP)),Charsets.UTF_8)
  }catch(_:Exception){context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().remove(name).apply();null}
 }
 @Synchronized private fun credentials(context:Context):Pair<String,String>{
  val id=read(context,DEVICE_ID)?:UUID.randomUUID().toString().also{save(context,DEVICE_ID,it)}
  val token=read(context,DEVICE_TOKEN)?:ByteArray(32).also(SecureRandom()::nextBytes)
   .let{Base64.encodeToString(it,Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)}
   .also{save(context,DEVICE_TOKEN,it)}
  return id to token
 }
 private fun post(context:Context,action:String):JSONObject{
  val (id,token)=credentials(context)
  return post(JSONObject().put("action",action).put("deviceId",id).put("token",token))
 }
 private fun post(payload:JSONObject):JSONObject{
  val c=(URL(ENDPOINT).openConnection() as HttpURLConnection).apply{
   requestMethod="POST";connectTimeout=12000;readTimeout=15000;doOutput=true
   setRequestProperty("Content-Type","application/json");setRequestProperty("Cache-Control","no-store")
  }
  try{
   c.outputStream.use{it.write(payload.toString().toByteArray(Charsets.UTF_8))}
   val status=c.responseCode
   val stream=if(status in 200..299)c.inputStream else c.errorStream
   val response=stream?.bufferedReader()?.use{it.readText()}.orEmpty()
   check(status in 200..299){runCatching{JSONObject(response).optString("error")}.getOrNull()?.takeIf{it.isNotBlank()}?:"Push request failed ($status)"}
   return JSONObject(response)
  }finally{c.disconnect()}
 }
}
