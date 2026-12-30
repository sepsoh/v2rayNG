package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.compose.AppTopBar

@Composable
fun MainTopBar(
    isLoading: Boolean,
    showServerList: Boolean,
    isUpdatingSubscription: Boolean,
    isTestingGemini: Boolean,
    onOpenServerList: () -> Unit,
    onCloseServerList: () -> Unit,
    onTestGemini: () -> Unit,
    onRefreshSubscription: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    AppTopBar(
        title = stringResource(if (showServerList) R.string.title_server else R.string.app_name),
        onBackClick = onCloseServerList,
        isLoading = isLoading || isTestingGemini,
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
            if (showServerList) {
                IconButton(
                    onClick = onTestGemini,
                    enabled = !isTestingGemini,
                ) {
                    if (isTestingGemini) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            painterResource(R.drawable.ic_gemini_24dp),
                            contentDescription = stringResource(R.string.title_gemini_check)
                        )
                    }
                }
                IconButton(
                    onClick = onRefreshSubscription,
                    enabled = !isUpdatingSubscription,
                ) {
                    if (isUpdatingSubscription) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            painterResource(R.drawable.ic_refresh_24dp),
                            contentDescription = stringResource(R.string.action_refresh_subscription)
                        )
                    }
                }
            } else {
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
