package com.mariomanhique.drip

import androidx.compose.ui.window.ComposeUIViewController
import com.mariomanhique.drip.auth.AuthService
import com.mariomanhique.drip.data.Backend
import com.mariomanhique.drip.di.initKoin

private var started = false

/** [auth] is the Swift Firebase implementation. */
fun MainViewController(auth: AuthService, backend: Backend, subjectCutter: SwiftSubjectCutter) = ComposeUIViewController(
    configure = {
        if (!started) {   
            started = true
            initKoin(auth = auth, backend = backend) 
        }
    },
) { App(sharer = IosSharer, photoPicker = IosPhotoPicker, voiceTools = IosVoiceTools(), faceBlurrer = IosFaceBlurrer, subjectCutter = IosSubjectCutter(subjectCutter), avatarChecker = IosAvatarChecker, iosStyle = true, nativeTabBar = { s, o -> IosNativeTabBar(s, o) }) }
  
