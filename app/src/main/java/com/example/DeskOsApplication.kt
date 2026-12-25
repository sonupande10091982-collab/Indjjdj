package com.example

import android.app.Application
import com.example.data.apps.InstalledAppsRepository
import com.example.data.drive.GoogleDriveApi
import com.example.data.drive.GoogleDriveOAuth
import com.example.data.files.LocalFileRepository
import com.example.data.lan.LanConfigStore
import com.example.data.lan.SmbClient
import com.example.data.lan.WebDavClient
import com.example.data.pdf.PdfEngine
import com.example.data.security.KeystoreVault
import com.example.data.storage.DeskOsDatabase
import com.example.data.storage.SettingsStore
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class AppContainer(context: Application) {
    val vault = KeystoreVault(context)
    val settingsStore = SettingsStore(context)
    val database = DeskOsDatabase.getInstance(context)
    val driveOAuth = GoogleDriveOAuth(vault)
    val driveApi = GoogleDriveApi(driveOAuth)
    val localFiles = LocalFileRepository(context)
    val lanConfigStore = LanConfigStore(vault)
    val webDavClient = WebDavClient()
    val smbClient = SmbClient()
    val pdfEngine = PdfEngine(context)
    val installedApps = InstalledAppsRepository(context)
}

class DeskOsApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
        container = AppContainer(this)
    }
}
