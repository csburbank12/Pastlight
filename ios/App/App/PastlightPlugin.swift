import Foundation
import UIKit
import GameKit
import Capacitor

/// The web view controller Pastlight runs in. It registers the app's own native plugin.
class MainViewController: CAPBridgeViewController {
    override open func capacitorDidLoad() {
        bridge?.registerPluginInstance(PastlightPlugin())
    }
}

/// Native features for Pastlight: haptics, the share sheet and Game Center.
/// JavaScript reaches it with Capacitor.nativePromise('Pastlight', method, options).
@objc(PastlightPlugin)
public class PastlightPlugin: CAPPlugin, CAPBridgedPlugin {
    public let identifier = "PastlightPlugin"
    public let jsName = "Pastlight"
    public let pluginMethods: [CAPPluginMethod] = [
        CAPPluginMethod(name: "haptic", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "share", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "gcSignIn", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "gcStatus", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "gcSubmit", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "gcShow", returnType: CAPPluginReturnPromise)
    ]

    // MARK: Haptics

    /// style: light, medium, heavy, soft, rigid, selection, success, warning, error
    @objc func haptic(_ call: CAPPluginCall) {
        let style = call.getString("style") ?? "light"
        DispatchQueue.main.async {
            switch style {
            case "success":
                UINotificationFeedbackGenerator().notificationOccurred(.success)
            case "warning":
                UINotificationFeedbackGenerator().notificationOccurred(.warning)
            case "error":
                UINotificationFeedbackGenerator().notificationOccurred(.error)
            case "selection":
                UISelectionFeedbackGenerator().selectionChanged()
            default:
                let impact: UIImpactFeedbackGenerator.FeedbackStyle
                switch style {
                case "heavy": impact = .heavy
                case "medium": impact = .medium
                case "soft": impact = .soft
                case "rigid": impact = .rigid
                default: impact = .light
                }
                UIImpactFeedbackGenerator(style: impact).impactOccurred()
            }
            call.resolve()
        }
    }

    // MARK: Share sheet

    /// options: text (string), image (base64 or data URL of a PNG or JPEG)
    @objc func share(_ call: CAPPluginCall) {
        let text = call.getString("text")
        let image = call.getString("image")
        DispatchQueue.main.async { [weak self] in
            var items: [Any] = []
            if let encoded = image {
                let raw = encoded.components(separatedBy: ",").last ?? encoded
                if let data = Data(base64Encoded: raw, options: .ignoreUnknownCharacters),
                   let picture = UIImage(data: data) {
                    items.append(picture)
                }
            }
            if let text = text, !text.isEmpty {
                items.append(text)
            }
            guard !items.isEmpty, let host = self?.bridge?.viewController else {
                call.reject("Nothing to share")
                return
            }
            let sheet = UIActivityViewController(activityItems: items, applicationActivities: nil)
            if let popover = sheet.popoverPresentationController {
                popover.sourceView = host.view
                popover.sourceRect = CGRect(x: host.view.bounds.midX, y: host.view.bounds.maxY - 80, width: 1, height: 1)
                popover.permittedArrowDirections = []
            }
            sheet.completionWithItemsHandler = { _, completed, _, _ in
                call.resolve(["completed": completed])
            }
            host.present(sheet, animated: true)
        }
    }

    // MARK: Game Center

    /// Starts Game Center sign-in. Resolves once Game Center reports back.
    @objc func gcSignIn(_ call: CAPPluginCall) {
        DispatchQueue.main.async { [weak self] in
            let player = GKLocalPlayer.local
            if player.isAuthenticated {
                call.resolve(["authenticated": true])
                return
            }
            var answered = false
            player.authenticateHandler = { signInController, _ in
                if let signInController = signInController {
                    self?.bridge?.viewController?.present(signInController, animated: true)
                    return
                }
                if !answered {
                    answered = true
                    call.resolve(["authenticated": GKLocalPlayer.local.isAuthenticated])
                }
            }
        }
    }

    @objc func gcStatus(_ call: CAPPluginCall) {
        call.resolve(["authenticated": GKLocalPlayer.local.isAuthenticated])
    }

    /// options: leaderboard (id), score (integer)
    @objc func gcSubmit(_ call: CAPPluginCall) {
        guard let board = call.getString("leaderboard"), !board.isEmpty else {
            call.reject("Missing leaderboard")
            return
        }
        let score = call.getInt("score") ?? 0
        guard GKLocalPlayer.local.isAuthenticated else {
            call.resolve(["submitted": false])
            return
        }
        GKLeaderboard.submitScore(score, context: 0, player: GKLocalPlayer.local, leaderboardIDs: [board]) { error in
            if let error = error {
                call.reject(error.localizedDescription)
            } else {
                call.resolve(["submitted": true])
            }
        }
    }

    /// options: leaderboard (optional id). Opens the Game Center dashboard.
    @objc func gcShow(_ call: CAPPluginCall) {
        let board = call.getString("leaderboard")
        DispatchQueue.main.async {
            guard GKLocalPlayer.local.isAuthenticated else {
                call.resolve(["shown": false, "authenticated": false])
                return
            }
            if #available(iOS 18.0, *), let board = board, !board.isEmpty {
                GKAccessPoint.shared.trigger(leaderboardID: board, playerScope: .global, timeScope: .allTime) {}
            } else {
                GKAccessPoint.shared.trigger(state: .leaderboards) {}
            }
            call.resolve(["shown": true, "authenticated": true])
        }
    }
}
