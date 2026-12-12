package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.compose.AppTopBar

@Composable
fun MainTopBar(
    isLoading: Boolean,
    showServerList: Boolean,
    onOpenServerList: () -> Unit,
    onCloseServerList: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    AppTopBar(
        title = stringResource(if (showServerList) R.string.title_server else R.string.app_name),
        onBackClick = onCloseServerList,
        isLoading = isLoading,
        navigationIcon = {
            if (showServerList) {
                IconButton(onClick = onCloseServerList) {
                    Icon(
                        painterResource(R.drawable.ic_arrow_back_24dp),
                        contentDescription = stringResource(R.string.acc_back)
                    )
                }
            }
        },
        actions = {
            if (!showServerList) {
                IconButton(onClick = onOpenServerList) {
                    Icon(
                        painterResource(R.drawable.ic_dns_24dp),
                        contentDescription = stringResource(R.string.title_server)
                    )
                }
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    painterResource(R.drawable.ic_settings_24dp),
                    contentDescription = stringResource(R.string.title_settings)
                )
            }
        }
    )
}
