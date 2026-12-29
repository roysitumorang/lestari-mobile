package id.lestari.mobile.ui.common

import android.content.Context
import android.util.Log
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/**
 * Opens the camera scanner of Google Play services. [onError]: it isn't on this phone, is still being installed, or can't
 * start; people can go on typing the code.
 */
fun scanBarcode(context: Context, onCode: (String) -> Unit, onError: () -> Unit) {
    val options = GmsBarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E, Barcode.FORMAT_CODE_128, Barcode.FORMAT_CODE_39, Barcode.FORMAT_QR_CODE)
        .enableAutoZoom()
        .build()
    val scan = runCatching { GmsBarcodeScanning.getClient(context, options).startScan() }
        .onFailure { Log.e("Scanner", "The camera scanner can't start", it) }
        .getOrElse { return onError() }
    scan.addOnSuccessListener { barcode -> barcode.rawValue?.let(onCode) }
        .addOnFailureListener {
            Log.w("Scanner", "The camera scanner failed", it)
            onError()
        }
}
