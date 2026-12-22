package de.stundentakt.ui.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import de.stundentakt.domain.PackageName
import java.text.Collator
import java.util.Locale

data class InstalledAppInfo(
    val packageName: PackageName,
    val label: String,
    val icon: Drawable? = null,
    val isInstalled: Boolean = true,
)

/**
 * Liefert auswählbare Launcher-Apps (PERM-03, PLAN-12, PLAN-13) sowie Informationen über
 * bereits in Plänen gespeicherte (ggf. deinstallierte) Apps (PLAN-14).
 */
interface AppCatalog {
    fun loadSelectableApps(): List<InstalledAppInfo>
    fun resolveApps(packages: Set<PackageName>): Map<PackageName, InstalledAppInfo>
}

class AndroidAppCatalog(
    private val context: Context,
) : AppCatalog {
    private val packageManager: PackageManager get() = context.packageManager

    override fun loadSelectableApps(): List<InstalledAppInfo> {
        val protectedPackages = protectedPackages()
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = packageManager.queryIntentActivities(launcherIntent, 0)
        val collator = Collator.getInstance(Locale.getDefault()).apply {
            strength = Collator.PRIMARY
        }

        val byPackage = LinkedHashMap<PackageName, InstalledAppInfo>()
        for (resolveInfo in activities) {
            val activityInfo = resolveInfo.activityInfo ?: continue
            val pkg = PackageName(activityInfo.packageName)
            if (pkg in protectedPackages) continue
            if (pkg in byPackage) continue
            val label = resolveInfo.loadLabel(packageManager)?.toString()?.takeIf { it.isNotBlank() } ?: pkg.value
            val icon = runCatching { resolveInfo.loadIcon(packageManager) }.getOrNull()
            byPackage[pkg] = InstalledAppInfo(
                packageName = pkg,
                label = label,
                icon = icon,
                isInstalled = true,
            )
        }
        return byPackage.values.sortedWith { a, b ->
            val cmp = collator.compare(a.label, b.label)
            if (cmp != 0) cmp else a.packageName.value.compareTo(b.packageName.value)
        }
    }

    override fun resolveApps(packages: Set<PackageName>): Map<PackageName, InstalledAppInfo> {
        val result = LinkedHashMap<PackageName, InstalledAppInfo>(packages.size)
        for (pkg in packages) {
            result[pkg] = try {
                val appInfo = packageManager.getApplicationInfo(pkg.value, 0)
                val label = packageManager.getApplicationLabel(appInfo).toString().takeIf { it.isNotBlank() } ?: pkg.value
                val icon = runCatching { packageManager.getApplicationIcon(appInfo) }.getOrNull()
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    icon = icon,
                    isInstalled = true,
                )
            } catch (_: PackageManager.NameNotFoundException) {
                InstalledAppInfo(
                    packageName = pkg,
                    label = pkg.value,
                    icon = null,
                    isInstalled = false,
                )
            }
        }
        return result
    }

    /**
     * PLAN-12: Geschützte Apps — Standard-Telefon, Standard-SMS, Systemeinstellungen,
     * aktiver Launcher und Stundentakt selbst.
     */
    internal fun protectedPackages(): Set<PackageName> = buildSet {
        add(PackageName(context.packageName))

        runCatching {
            context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
        }.getOrNull()?.takeIf { it.isNotBlank() }?.let { add(PackageName(it)) }

        runCatching {
            Telephony.Sms.getDefaultSmsPackage(context)
        }.getOrNull()?.takeIf { it.isNotBlank() }?.let { add(PackageName(it)) }

        val settingsIntent = Intent(Settings.ACTION_SETTINGS)
        packageManager.queryIntentActivities(settingsIntent, 0).forEach { info ->
            info.activityInfo?.packageName?.takeIf { it.isNotBlank() }?.let { add(PackageName(it)) }
        }

        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val defaultHome = packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
        if (!defaultHome.isNullOrBlank() && defaultHome != "android") {
            add(PackageName(defaultHome))
        } else {
            packageManager.queryIntentActivities(homeIntent, 0).forEach { info ->
                info.activityInfo?.packageName?.takeIf { it.isNotBlank() }?.let { add(PackageName(it)) }
            }
        }
    }
}
