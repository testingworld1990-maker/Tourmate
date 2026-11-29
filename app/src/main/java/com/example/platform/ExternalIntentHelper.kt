package com.example.platform

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.widget.Toast
import com.example.domain.model.Itinerary
import java.util.Calendar

object ExternalIntentHelper {

    fun launchUpiPayment(
        context: Context,
        payeeVpa: String,
        payeeName: String,
        amountInr: Int,
        note: String
    ) {
        val uri = Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", payeeVpa)
            .appendQueryParameter("pn", payeeName)
            .appendQueryParameter("tn", note)
            .appendQueryParameter("am", amountInr.toString())
            .appendQueryParameter("cu", "INR")
            .build()

        val intent = Intent(Intent.ACTION_VIEW, uri)
        val chooser = Intent.createChooser(intent, "Pay ₹$amountInr via UPI / Google Pay")
        runCatching { context.startActivity(chooser) }
            .onFailure {
                Toast.makeText(context, "No UPI app installed. Amount: ₹$amountInr to $payeeName", Toast.LENGTH_LONG).show()
            }
    }

    fun openBookingPartner(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        runCatching { context.startActivity(intent) }
            .onFailure { Toast.makeText(context, "Could not open booking partner.", Toast.LENGTH_SHORT).show() }
    }

    fun exportItineraryToCalendar(context: Context, itinerary: Itinerary) {
        val firstStop = itinerary.days.firstOrNull()?.stops?.firstOrNull()
        val cal = Calendar.getInstance()
        if (firstStop != null) {
            cal.set(Calendar.HOUR_OF_DAY, firstStop.startMinuteOfDay / 60)
            cal.set(Calendar.MINUTE, firstStop.startMinuteOfDay % 60)
        }
        val startMillis = cal.timeInMillis
        val endMillis = startMillis + 3 * 60 * 60 * 1000L

        val description = buildString {
            appendLine("TourMate AI Trip: ${itinerary.title}")
            itinerary.days.forEach { day ->
                appendLine(day.label)
                day.stops.forEach { stop ->
                    appendLine("• ${stop.name.userScript} (${stop.name.localScript}) - Bus: ${stop.busBoardRoute.localScript}")
                }
            }
            appendLine("Return Hub: ${itinerary.returnHub.userScript}")
        }

        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, "TourMate: ${itinerary.title}")
            putExtra(CalendarContract.Events.EVENT_LOCATION, "${itinerary.destination} (${itinerary.destinationLocalScript})")
            putExtra(CalendarContract.Events.DESCRIPTION, description)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
        }
        runCatching { context.startActivity(intent) }
            .onFailure { Toast.makeText(context, "Calendar app unavailable.", Toast.LENGTH_SHORT).show() }
    }

    fun shareSosLocation(
        context: Context,
        emergencyContactPhone: String,
        city: String,
        lat: Double?,
        lng: Double?
    ) {
        val mapsLink = if (lat != null && lng != null) {
            "https://maps.google.com/?q=$lat,$lng"
        } else {
            "Location approx: $city"
        }
        val body = "EMERGENCY SOS from TourMate AI! I need help in $city. Live location: $mapsLink"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, body)
            if (emergencyContactPhone.isNotBlank()) {
                putExtra("address", emergencyContactPhone)
            }
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Send Emergency SOS Location")) }
            .onFailure { Toast.makeText(context, body, Toast.LENGTH_LONG).show() }
    }

    fun dialEmergencyNumber(context: Context, phone: String) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
        runCatching { context.startActivity(intent) }
    }

    fun openGeoLocation(context: Context, lat: Double, lng: Double, label: String) {
        val encoded = Uri.encode(label)
        val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng($encoded)"))
        val webMapsIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=$lat,$lng"))
        runCatching { context.startActivity(geoIntent) }
            .onFailure {
                runCatching { context.startActivity(webMapsIntent) }
                    .onFailure { Toast.makeText(context, "Map app unavailable for $label ($lat, $lng)", Toast.LENGTH_SHORT).show() }
            }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
    }

    fun shareTextRecap(context: Context, title: String, content: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, content)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share TourMate Recap")) }
    }

    fun shareTripCardToWhatsApp(context: Context, summaryText: String) {
        copyToClipboard(context, "TourMate Trip Card", summaryText)
        val whatsappIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            setPackage("com.whatsapp")
            putExtra(Intent.EXTRA_TEXT, summaryText)
        }
        runCatching { context.startActivity(whatsappIntent) }
            .onFailure {
                val genericIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "TourMate AI Trip Card")
                    putExtra(Intent.EXTRA_TEXT, summaryText)
                }
                runCatching { context.startActivity(Intent.createChooser(genericIntent, "Share Trip Card (Copied to Clipboard)")) }
                    .onFailure { Toast.makeText(context, "Trip Card copied to clipboard!", Toast.LENGTH_LONG).show() }
            }
    }
}
