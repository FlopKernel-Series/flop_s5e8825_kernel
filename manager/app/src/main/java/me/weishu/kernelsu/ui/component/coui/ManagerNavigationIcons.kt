package me.weishu.kernelsu.ui.component.coui

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.itos.coui.R as CouiR
import me.weishu.kernelsu.R

@Composable
fun ManagerNextIcon(modifier: Modifier = Modifier) {
    Icon(painterResource(R.drawable.manager_coui_next), contentDescription = null, modifier = modifier)
}

@Composable
internal fun CouiPopupIcon(modifier: Modifier = Modifier, contentDescription: String? = null) {
    Icon(painterResource(CouiR.drawable.coui_pop_up_next), contentDescription, modifier)
}

@Composable
fun ManagerMoreIcon(contentDescription: String?) {
    Icon(painterResource(R.drawable.manager_coui_more), contentDescription)
}
