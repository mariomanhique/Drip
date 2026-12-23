import SwiftUI
import FirebaseCore
import GoogleSignIn
import Shared

@main
struct iOSApp: App {
    // @UIApplicationDelegateAdaptor(AppDelegate.self) var appDelegate

    init() {
        FirebaseApp.configure()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                .onOpenURL { url in
                    if !GIDSignIn.sharedInstance.handle(url) {
                        _ = DeepLink.shared.handleUrl(url: url.absoluteString)
                    }
                }
        }
    }
}
