package com.a143.superiorcollege

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun OnboardingPager(
    pages: List<OnboardingPage>,
    onFinish: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize()) {

        // 1. Sliding Content
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f)
        ) { pageIndex ->
            OnboardingScreenContent(page = pages[pageIndex])
        }

        // 2. Bottom Navigation
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Indicators
            Row(
                modifier = Modifier.height(20.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(pages.size) { iteration ->
                    val color = if (pagerState.currentPage == iteration)
                        MaterialTheme.colorScheme.primary
                    else
                        Color.LightGray
                    Box(
                        modifier = Modifier
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(color)
                            .size(10.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))

            // Button
            Button(
                onClick = {
                    scope.launch {
                        if (pagerState.currentPage < pages.size - 1) {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        } else {
                            onFinish()
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(12.dp),
                //-- THE section to change colors of button
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF047f79),
                    contentColor = Color.White
                )
            ) {
                Text(text = if (pagerState.currentPage == pages.size - 1) "Get Started" else "Next")
            }
        }
    }
}

@Composable
fun OnboardingScreenContent(page: OnboardingPage) {
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        // --- TOP 50%: BACKGROUND IMAGE AREA ---
        Box(
            modifier = Modifier
                .weight(1f) // This sets the height to exactly 50%
                .fillMaxWidth()
        ) {
            // 1. The Background Image (The static photo for this page)
            Image(
                painter = painterResource(id = page.backgroundimage),
                contentDescription = null,
                contentScale = ContentScale.Crop, // Fills the 50% area completely
                alignment = Alignment.BottomCenter,
                modifier = Modifier.fillMaxSize()

            )

            // 2. The Foreground Image (The illustration on top)
            // If you don't want this on top, you can remove this Image block
            Image(
                painter = painterResource(id = page.foregroundimage),
                contentDescription = null,
                contentScale = ContentScale.Fit, // Fits inside without cropping
                modifier = Modifier
                    .fillMaxSize()
                    .padding(40.dp) // Adds padding so it floats in the middle
            )
        }

        // --- BOTTOM 50%: TEXT AREA ---
        Column(
            modifier = Modifier
                .weight(0.5f) // The other 50%
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = page.title,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold,
                // --- CHANGE THIS LINE TO YOUR DESIRED COLOR ---
                color = Color(0xFF009688) // Example: Teal color
                // OR use a theme color:
                // color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = page.description,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
            )
        }
    }
}
