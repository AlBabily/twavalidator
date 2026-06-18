package com.al.twa_validator

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.navigation.NavigationView
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.widget.Toolbar
import androidx.activity.OnBackPressedCallback

class HomeActivity : AppCompatActivity() {

    private lateinit var drawerLayout: DrawerLayout
    private var transferLauncher: TransferLauncher? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        transferLauncher = TransferLauncher(this)
        setContentView(R.layout.activity_home)

        val toolbar: Toolbar = findViewById(R.id.toolbar)
        setSupportActionBar(toolbar)

        drawerLayout = findViewById(R.id.drawer_layout)
        val navView: NavigationView = findViewById(R.id.nav_view)
        
        // Setup the hamburger icon toggle
        val toggle = ActionBarDrawerToggle(
            this, drawerLayout, toolbar,
            R.string.open_hamburger_menu,
            R.string.close_hamburger_menu
        )
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()



        navView.setNavigationItemSelectedListener { menuItem ->
            if (menuItem.itemId == R.id.nav_profile) {
                // Launch ProfileWebActivity (which is your TWA Launcher)

                transferLauncher?.launch(intent.extras)
            }
            drawerLayout.closeDrawer(GravityCompat.START)
            true
        }

        // Handle back button to close drawer if open
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    override fun onDestroy() {
        transferLauncher?.onDestroy()
        super.onDestroy()
    }
}
