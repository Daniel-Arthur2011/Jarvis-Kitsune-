package com.example.modules

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings

enum class SystemAction(val label: String, val subtitle: String) {
    SETTINGS("Configurações", "Abrir ajustes do Android"),
    BLUETOOTH_SETTINGS("Ajustes Bluetooth", "Gerenciar pareamento real no sistema"),
    ALARM("Alarmes", "Abrir relógio do sistema"),
    CALCULATOR("Calculadora", "Abrir aplicativo de calculadora"),
    BROWSER("Navegador", "Abrir navegador padrão")
}

object SystemAppControlHelper {
    /**
     * Executa uma Intent real do sistema Android e retorna mensagem de erro em caso de falha.
     */
    fun launch(context: Context, action: SystemAction): String? {
        val intent = when (action) {
            SystemAction.SETTINGS -> Intent(Settings.ACTION_SETTINGS)
            SystemAction.BLUETOOTH_SETTINGS -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            SystemAction.ALARM -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            SystemAction.CALCULATOR -> Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_CALCULATOR)
            }
            SystemAction.BROWSER -> Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(intent)
            null
        } catch (_: ActivityNotFoundException) {
            "Nenhum aplicativo compatível encontrado para: ${action.label}."
        } catch (e: Exception) {
            "Não foi possível abrir ${action.label}: ${e.localizedMessage ?: "erro do sistema"}."
        }
    }
}
