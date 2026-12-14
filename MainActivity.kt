package com.medo.reminder

import android.app.*
import android.content.*
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

data class Med(val time:String,val name:String,val dose:String,val rule:String,val taken:Boolean=false)

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("medo", MODE_PRIVATE) }
    private val teal = 0xFF126E66.toInt()
    private val bg = 0xFFF4F8F6.toInt()
    private var selectedDay = 0
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private var meds = mutableListOf<Med>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createChannel()
        loadMeds()
        if (!prefs.getBoolean("seeded", false)) {
            meds = readSeed()
            prefs.edit().putBoolean("seeded", true).apply()
            saveMeds()
        }
        buildUi()
        requestNotificationPermission()
        scheduleAll()
    }

    private fun buildUi() {
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(22,24,22,30); setBackgroundColor(bg) }
        scroll.addView(root)
        root.addView(TextView(this).apply { text="✚  MEDO"; textSize=25f; setTextColor(teal); setTypeface(null,1) })
        root.addView(TextView(this).apply { text="ზრუნვა ყოველდღე · პირველი 14 დღე"; textSize=13f; setTextColor(0xFF718784.toInt()); setPadding(0,4,0,18) })
        val warning = TextView(this).apply {
            text="მნიშვნელოვანია: PDF-ის განრიგი შეტანილია საწყის ჩანაწერად. ყველა დოზა, დრო და წესი ექიმმა ან ფარმაცევტმა უნდა დაადასტუროს. აპლიკაცია სამედიცინო რჩევას არ იძლევა."
            setTextColor(0xFF76532C.toInt()); textSize=12f; setPadding(14,14,14,14); setBackgroundColor(0xFFFFF1D9.toInt())
        }
        root.addView(warning)
        root.addView(TextView(this).apply { text="აირჩიე კურსის დღე"; textSize=18f; setTextColor(0xFF173D3A.toInt()); setTypeface(null,1); setPadding(0,20,0,8) })
        val days = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        for (i in 0 until 14) {
            val b=Button(this).apply { text="${i+1}"; textSize=11f; minWidth=0; setPadding(0,0,0,0); setOnClickListener { selectedDay=i; render() } }
            days.addView(b, LinearLayout.LayoutParams(0,48,1f).apply { setMargins(2,0,2,0) })
        }
        root.addView(days)
        status=TextView(this).apply { textSize=15f; setTextColor(teal); setPadding(0,18,0,10); setTypeface(null,1) }
        root.addView(status)
        list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        root.addView(list)
        val add=Button(this).apply { text="＋ წამლის დამატება"; setBackgroundColor(teal); setTextColor(-1); setOnClickListener { addMedicine() } }
        root.addView(add, LinearLayout.LayoutParams(-1,54).apply { topMargin=18 })
        val foot=TextView(this).apply { text="ჩანაწერები ინახება ამ ტელეფონში. შეხსენებებისთვის დაუშვი შეტყობინებები და გამორთე აპისთვის ბატარეის მკაცრი შეზღუდვები."; textSize=11f; setTextColor(0xFF718784.toInt()); setPadding(0,18,0,0) }
        root.addView(foot)
        setContentView(scroll)
        render()
    }

    private fun render() {
        list.removeAllViews()
        val day = meds.sortedBy { it.time }
        status.text="დღე ${selectedDay+1} / 14 · ${day.size} ჩანაწერი"
        for (m in day) {
            val card=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(14,12,14,12); setBackgroundColor(-1) }
            card.addView(TextView(this).apply { text="${m.time}   ${m.name}"; textSize=16f; setTextColor(0xFF173D3A.toInt()); setTypeface(null,1) })
            card.addView(TextView(this).apply { text="${m.dose}\n${m.rule}"; textSize=12f; setTextColor(0xFF718784.toInt()); setPadding(0,6,0,8) })
            val row=LinearLayout(this)
            row.addView(Button(this).apply { text=if(m.taken) "✓ მიღებულია" else "მივიღე"; setOnClickListener { toggle(m) } })
            row.addView(Button(this).apply { text="რედაქტირება"; setOnClickListener { editMedicine(m) } })
            card.addView(row)
            list.addView(card, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=9 })
        }
        val all=TextView(this).apply { text="PDF-ის შენიშვნები"; textSize=16f; setTextColor(teal); setTypeface(null,1); setPadding(0,18,0,8) }
        list.addView(all)
        for(n in readNotes()) list.addView(TextView(this).apply { text="• $n"; textSize=11f; setTextColor(0xFF718784.toInt()); setPadding(4,4,4,8) })
    }

    private fun toggle(m:Med) {
        val i=meds.indexOfFirst { it.time==m.time && it.name==m.name }
        if(i>=0){ meds[i]=m.copy(taken=!m.taken); saveMeds(); render() }
    }
    private fun addMedicine() { showEditor(null) }
    private fun editMedicine(m:Med) { showEditor(m) }
    private fun showEditor(old:Med?) {
        val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(24,10,24,10) }
        fun field(hint:String, value:String=""):EditText { val e=EditText(this); e.hint=hint; e.setText(value); box.addView(e); return e }
        val name=field("წამლის დასახელება",old?.name?:"")
        val dose=field("დოზა / რაოდენობა",old?.dose?:"")
        val time=field("საათი (მაგ. 09:00)",old?.time?:"09:00")
        val rule=field("აღწერა — როდის და როგორ მიიღოს",old?.rule?:"")
        AlertDialog.Builder(this).setTitle(if(old==null)"წამლის დამატება" else "წამლის რედაქტირება").setView(box)
            .setPositiveButton("შენახვა"){_,_-> if(name.text.isNotBlank() && time.text.isNotBlank()){
                if(old!=null) meds.remove(old)
                meds.add(Med(time.text.toString(),name.text.toString(),dose.text.toString(),rule.text.toString()))
                saveMeds(); render(); scheduleAll()
            }}.setNegativeButton("გაუქმება",null).show()
    }

    private fun readSeed():MutableList<Med> {
        val json=assets.open("first_14_days.json").bufferedReader().use{it.readText()}
        val arr=JSONObject(json).getJSONArray("schedule")
        val out= mutableListOf<Med>()
        for(i in 0 until arr.length()){ val o=arr.getJSONArray(i); out.add(Med(o.getString(0),o.getString(1),o.getString(2),o.getString(3))) }
        return out
    }
    private fun readNotes():List<String> {
        val json=assets.open("first_14_days.json").bufferedReader().use{it.readText()}
        val a=JSONObject(json).getJSONArray("notes"); return (0 until a.length()).map{a.getString(it)}
    }
    private fun saveMeds() {
        val a=JSONArray()
        meds.forEach { m->a.put(JSONObject().put("time",m.time).put("name",m.name).put("dose",m.dose).put("rule",m.rule).put("taken",m.taken)) }
        prefs.edit().putString("meds",a.toString()).apply()
    }
    private fun loadMeds() {
        val raw=prefs.getString("meds",null)?:return
        try { val a=JSONArray(raw); for(i in 0 until a.length()){val o=a.getJSONObject(i); meds.add(Med(o.getString("time"),o.getString("name"),o.optString("dose"),o.optString("rule"),o.optBoolean("taken"))) } } catch(_:Exception){}
    }
    private fun createChannel() {
        val channel=NotificationChannel("medo_reminders","MEDO შეხსენებები",NotificationManager.IMPORTANCE_HIGH).apply { description="წამლების მიღების შეხსენებები" }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
    private fun requestNotificationPermission() {
        if(android.os.Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),100)
    }
    private fun scheduleAll() {
        val am=getSystemService(ALARM_SERVICE) as AlarmManager
        val base=Calendar.getInstance().apply { set(2026,Calendar.DECEMBER,15,0,0,0); set(Calendar.MILLISECOND,0) }
        for(day in 0 until 14) for((idx,m) in meds.withIndex()) {
            val parts=m.time.split(":"); if(parts.size!=2) continue
            val c=(base.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH,day); set(Calendar.HOUR_OF_DAY,parts[0].toIntOrNull()?:0); set(Calendar.MINUTE,parts[1].toIntOrNull()?:0) }
            if(c.timeInMillis<System.currentTimeMillis()) continue
            val intent=Intent(this,ReminderReceiver::class.java).putExtra("title",m.name).putExtra("body","${m.dose}. ${m.rule}").putExtra("id",day*1000+idx)
            val pi=PendingIntent.getBroadcast(this,day*1000+idx,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            try { if(android.os.Build.VERSION.SDK_INT>=31 && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,c.timeInMillis,pi) else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,c.timeInMillis,pi) } catch(_:SecurityException){ am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,c.timeInMillis,pi) }
        }
    }
}

class ReminderReceiver:BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        val title=intent.getStringExtra("title")?: "წამლის შეხსენება"
        val body=intent.getStringExtra("body")?: "შეამოწმე შენი განრიგი."
        val n=Notification.Builder(context,"medo_reminders")
            .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("MEDO · $title")
            .setContentText(body).setStyle(Notification.BigTextStyle().bigText(body))
            .setAutoCancel(true).build()
        context.getSystemService(NotificationManager::class.java).notify(intent.getIntExtra("id",1),n)
    }
}
class BootReceiver:BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        if(intent.action==Intent.ACTION_BOOT_COMPLETED) {
            // The app re-schedules remaining alarms the next time it is opened.
        }
    }
}
