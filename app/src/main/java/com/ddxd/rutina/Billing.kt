package com.ddxd.rutina

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams

class IronStreakApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Billing.init(this)
    }
}

/** Estado de IronStreak Pro. */
object Pro {
    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences("pro_state", Context.MODE_PRIVATE)

    fun isPro(ctx: Context): Boolean =
        prefs(ctx).getBoolean("owned", false) || (BuildConfig.DEBUG && prefs(ctx).getBoolean("debug", false))

    fun setOwned(ctx: Context, owned: Boolean) {
        prefs(ctx).edit().putBoolean("owned", owned).apply()
    }

    /** Solo en la versión de pruebas (APK de depuración): activar Pro sin pagar. */
    fun setDebug(ctx: Context, on: Boolean) {
        prefs(ctx).edit().putBoolean("debug", on).apply()
    }

    fun isDebugOn(ctx: Context) = prefs(ctx).getBoolean("debug", false)
}

/**
 * Compras con Google Play:
 *  - ironstreak_pro: pago único que desbloquea Pro;
 *  - tip_small / tip_medium / tip_large: propinas (consumibles).
 */
object Billing : PurchasesUpdatedListener {
    const val PRO = "ironstreak_pro"
    val TIPS = listOf("tip_small", "tip_medium", "tip_large")

    private lateinit var app: Context
    private var client: BillingClient? = null
    private val main = Handler(Looper.getMainLooper())
    private val details = HashMap<String, ProductDetails>()

    /** La pantalla visible se registra aquí para refrescarse tras cargar precios o comprar. */
    var onChange: (() -> Unit)? = null

    var ready = false
        private set

    fun init(ctx: Context) {
        app = ctx.applicationContext
        if (client != null) return
        client = BillingClient.newBuilder(app)
            .setListener(this)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection()
            .build()
        connect()
    }

    private fun connect() {
        client?.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    ready = true
                    queryProducts()
                    restore(false)
                }
            }

            override fun onBillingServiceDisconnected() {
                ready = false
            }
        })
    }

    private fun notifyUi() = main.post { onChange?.invoke() }

    private fun toast(msg: String) = main.post { Toast.makeText(app, msg, Toast.LENGTH_LONG).show() }

    private fun queryProducts() {
        val products = (listOf(PRO) + TIPS).map {
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(it)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder().setProductList(products).build()
        client?.queryProductDetailsAsync(params) { result, list ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                for (pd in list.productDetailsList) details[pd.productId] = pd
                notifyUi()
            }
        }
    }

    /** Precio con formato local, o null si Google Play no está disponible. */
    fun price(id: String): String? = details[id]?.oneTimePurchaseOfferDetails?.formattedPrice

    /** Comprueba qué compró el usuario (también sirve para «Restaurar compra»). */
    fun restore(showResult: Boolean) {
        val c = client
        if (c == null || !ready) {
            if (showResult) toast("Google Play no está disponible en este momento")
            return
        }
        val params = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        c.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) return@queryPurchasesAsync
            val owned = purchases.any { PRO in it.products && it.purchaseState == Purchase.PurchaseState.PURCHASED }
            Pro.setOwned(app, owned)
            purchases.forEach { handle(it, quiet = true) }
            if (showResult) toast(if (owned) "Pro restaurado ✓" else "No encontramos una compra de Pro en esta cuenta")
            notifyUi()
        }
    }

    /** Abre la compra. Devuelve false si el producto aún no está disponible. */
    fun buy(act: Activity, id: String): Boolean {
        val pd = details[id] ?: return false
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(pd).build())
            )
            .build()
        client?.launchBillingFlow(act, params)
        return true
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> purchases?.forEach { handle(it, quiet = false) }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> restore(true)
            BillingClient.BillingResponseCode.USER_CANCELED -> Unit
            else -> toast("No se pudo completar la compra (${result.responseCode})")
        }
    }

    private fun handle(p: Purchase, quiet: Boolean) {
        if (p.purchaseState == Purchase.PurchaseState.PENDING && !quiet) {
            toast("Pago pendiente: se activará en cuanto se confirme")
            return
        }
        if (p.purchaseState != Purchase.PurchaseState.PURCHASED) return
        if (PRO in p.products) {
            Pro.setOwned(app, true)
            if (!p.isAcknowledged) {
                client?.acknowledgePurchase(
                    AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()
                ) { }
            }
            if (!quiet) toast("¡Gracias! IronStreak Pro está activado 💜")
        } else if (p.products.any { it in TIPS }) {
            client?.consumeAsync(ConsumeParams.newBuilder().setPurchaseToken(p.purchaseToken).build()) { _, _ -> }
            if (!quiet) toast("¡Muchas gracias por tu apoyo! ❤️")
        }
        notifyUi()
    }
}
