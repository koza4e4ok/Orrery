import SampleShared
import SwiftUI
import UIKit

/// Hosts the Compose Zoom screen from :sample-shared (MainViewController.kt, #185).
struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

struct ContentView: View {
    var body: some View {
        // Inside the safe area, so the year row clears the status bar and the home indicator.
        ComposeView().ignoresSafeArea(.keyboard)
    }
}
