package com.example.timezonechecker

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Environment
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.semantics.dismiss
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.textfield.TextInputLayout
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.time.ZoneId
import com.google.android.material.dialog.MaterialAlertDialogBuilder // <-- Import this

class MainActivity : AppCompatActivity() {

    private lateinit var tvResult: TextView
    private lateinit var tvStatus: TextView
    private lateinit var actvSearch: AutoCompleteTextView
    private lateinit var searchLayout: TextInputLayout
    private lateinit var progressBar: ProgressBar
    private val REQUEST_WRITE_STORAGE = 1
    // In MainActivity.kt, at the top of the class
    private lateinit var tvCurrentLanguage: TextView
    private lateinit var btnLanguageSettings: ImageButton

    data class Country(val code: String, val englishName: String, val chineseName: String) {
        override fun toString(): String {
            return if (englishName == chineseName) englishName else "$englishName ($chineseName)"
        }
    }

    private val countryList = mutableListOf<Country>()
    private lateinit var countryAdapter: ArrayAdapter<Country>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Initialize views
        tvResult = findViewById(R.id.tv_result)
        tvStatus = findViewById(R.id.tv_status)
        actvSearch = findViewById(R.id.actv_search)
        searchLayout = findViewById(R.id.search_layout)
        progressBar = findViewById(R.id.progress_bar)
        tvCurrentLanguage = findViewById(R.id.tv_current_language)
        btnLanguageSettings = findViewById(R.id.btn_language_settings)

        updateLanguageDisplay()
        setupLanguageSettings()
        val btnAll = findViewById<Button>(R.id.btn_all_timezones)
        val btnExport = findViewById<Button>(R.id.btn_export)
        val btnClear = findViewById<Button>(R.id.btn_clear) // Get the new button

        requestStoragePermission()
        setupSearch()

        btnAll.setOnClickListener {
            runSearch("Getting all timezones...") { TimezoneChecker.getAllTimezonesFormatted() }
        }

        btnExport.setOnClickListener {
            exportResults()
        }
        // --- START OF THE NEW CODE ---
        // Set the click listener for the Clear button
        btnClear.setOnClickListener {
            tvResult.text = "" // Clear the main result text view
            tvStatus.text = "Ready | API Level: ${android.os.Build.VERSION.SDK_INT}" // Reset the status text
            Toast.makeText(this, "Display cleared", Toast.LENGTH_SHORT).show()
        }
        // --- END OF THE NEW CODE ---

        tvStatus.text = "Ready | API Level: ${android.os.Build.VERSION.SDK_INT}"
    }

    private fun updateLanguageDisplay() {
        // Get the current locale's display name and capitalize it
        val currentLocale = Locale.getDefault()
        tvCurrentLanguage.text = currentLocale.displayLanguage.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
        }
    }

    private fun setupLanguageSettings() {btnLanguageSettings.setOnClickListener {
        // Define the available languages (code to display name)
        val languages = mapOf(
            "en" to "English",
            "zh" to "中文 (Chinese)",
            "ja" to "日本語 (Japanese)",
            "fr" to "Français (French)",
            "de" to "Deutsch (German)",
            "es" to "Español (Spanish)"
        )
        val languageNames = languages.values.toTypedArray()

        // Create a settings dialog using MaterialAlertDialogBuilder for the View system
        MaterialAlertDialogBuilder(this) // <-- Use this instead of the Compose version
            .setTitle("Select Language")
            .setItems(languageNames) { dialog, which ->
                val selectedLanguageCode = languages.keys.elementAt(which)
                setAppLocale(selectedLanguageCode)
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }
    }

    private fun setAppLocale(languageCode: String) {
        val locale = Locale(languageCode)
        Locale.setDefault(locale)

        val resources = resources
        val config = resources.configuration
        config.setLocale(locale)
        resources.updateConfiguration(config, resources.displayMetrics)

        // Recreate the activity to apply the new language
        recreate()
    }

    private fun setupSearch() {
        // Populate the country list with both English and Chinese names
        countryList.clear() // Ensure the list is empty before populating
        Locale.getISOCountries().forEach { code ->
            if (code.isNotBlank()) {
                val englishName = Locale("en", code).displayCountry
                val chineseName = Locale("zh", code).displayCountry
                if (englishName.isNotBlank()) {
                    countryList.add(Country(code, englishName, chineseName))
                }
            }
        }

        countryAdapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, countryList.sortedBy { it.englishName })
        actvSearch.setAdapter(countryAdapter)

        // --- START OF THE FIX ---

        // 1. Set the click listener for the new search icon
        searchLayout.setEndIconOnClickListener {
            handleSearch(actvSearch.text.toString())
        }

        // 2. Set listener for when an item is selected from the dropdown
        actvSearch.setOnItemClickListener { parent, _, position, _ ->
            val selection = parent.getItemAtPosition(position)
            if (selection is Country) {
                handleSearch(selection)
            }
        }

        // 3. Set listener for when the user presses Enter on the keyboard
        actvSearch.setOnEditorActionListener { v, _, _ ->
            handleSearch(v.text.toString())
            true // Consume the event
        }

        // The TextWatcher is no longer needed and has been removed.

        // --- END OF THE FIX ---
    }


    // Overloaded function to handle selection from dropdown (Country object)
    private fun handleSearch(country: Country) {
        val status = "Checking timezones for ${country.englishName}..."
        runSearch(status) { TimezoneChecker.getTimezonesForCountry(country.code) }
        hideKeyboard()
    }

    // Overloaded function to handle manual text input (String)
    private fun handleSearch(searchText: String) {
        // Special case for Palestine
        if (searchText.equals("Palestine", ignoreCase = true) || searchText == "巴勒斯坦") {
            val palestineZoneIds = arrayOf("Asia/Gaza", "Asia/Hebron")
            runSearch("Checking timezones for Palestine...") {
                TimezoneChecker.getSpecificTimezones(palestineZoneIds)
            }
            hideKeyboard()
            return
        }

        // General search for city or country by text
        // Try to find a direct match from our country list first
        val matchedCountry = countryList.find {
            it.englishName.equals(searchText, ignoreCase = true) || it.chineseName == searchText
        }

        if (matchedCountry != null) {
            handleSearch(matchedCountry) // Call the other handleSearch function
        } else {
            // If no country matches, assume it's a city search
            val status = "Searching for city: $searchText..."
            runSearch(status) { TimezoneChecker.getTimezonesForCity(searchText) }
        }
        hideKeyboard()
    }

    private fun hideKeyboard() {
        val inputMethodManager = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        inputMethodManager.hideSoftInputFromWindow(actvSearch.windowToken, 0)
        actvSearch.clearFocus()
    }

    private fun runSearch(statusText: String, searchFunction: () -> String) {
        progressBar.visibility = View.VISIBLE
        tvStatus.text = statusText
        tvResult.text = "Please wait..."

        Thread {
            val startTime = System.currentTimeMillis()
            val result = try {
                searchFunction()
            } catch (e: Exception) {
                "Error: ${e.message}"
            }
            val timeTaken = System.currentTimeMillis() - startTime

            runOnUiThread {
                progressBar.visibility = View.GONE
                tvResult.text = result
                tvStatus.text = "Done! (${timeTaken} ms)"
            }
        }.start()
    }

    // --- Utility Functions (exportResults, requestStoragePermission, etc.) ---
    // These can remain the same
    private fun exportResults() {
        if (tvResult.text.toString().isEmpty() || tvResult.text.startsWith("Please")) {
            Toast.makeText(this, "Please get some data first", Toast.LENGTH_SHORT).show()
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Storage permission is required to export", Toast.LENGTH_SHORT).show()
            return
        }
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val fileName = "timezone_report_$timestamp.txt"
        val exportDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "TimezoneReports")
        if (!exportDir.exists()) {
            exportDir.mkdirs()
        }
        val exportFile = File(exportDir, fileName)
        val content = "Status: ${tvStatus.text}\n\n${tvResult.text}"
        val success = TimezoneChecker.exportToFile(content, exportFile)
        if (success) {
            tvStatus.text = "Exported to: ${exportFile.absolutePath}"
            Toast.makeText(this, "Export successful", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(this, "Export failed", Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestStoragePermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), REQUEST_WRITE_STORAGE)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_WRITE_STORAGE) {
            tvStatus.text = if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                "Storage permission granted"
            } else {
                "Storage permission denied"
            }
        }
    }
}
