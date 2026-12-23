package id.artago.mobile

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

@DrawableRes
fun sourceIcon(type: String) = when (type) {
    "Tunai" -> R.drawable.artago_cash
    MERCHANT -> R.drawable.artago_merchant
    "Dompet digital" -> R.drawable.artago_wallet
    else -> R.drawable.artago_bank
}

@DrawableRes
fun movementIcon(kind: Kind, category: String = "", adjustment: Boolean = false) = when {
    adjustment -> R.drawable.artago_adjust
    kind == Kind.MOVE -> R.drawable.artago_transfer
    category == QRIS -> R.drawable.artago_qr
    category == "Gaji" -> R.drawable.artago_salary
    category == "Makan" -> R.drawable.artago_food
    category == "Belanja" -> R.drawable.artago_bag
    category == "Transportasi" -> R.drawable.artago_transport
    category == "Tagihan" -> R.drawable.artago_bill
    kind == Kind.IN -> R.drawable.artago_deposit
    else -> R.drawable.artago_withdraw
}

@Composable
fun FinanceIcon(@DrawableRes icon: Int, tint: Color = LocalContentColor.current,
                modifier: Modifier = Modifier.size(22.dp)) {
    Icon(painterResource(icon), contentDescription = null, modifier = modifier, tint = tint)
}
