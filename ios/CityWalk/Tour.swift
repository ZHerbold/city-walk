import SwiftUI
import CoreLocation
import AVFoundation

struct Stop: Decodable, Identifiable {
    struct Camera: Decodable { let position, lookAt: [Float] }
    struct Geo: Decodable { let lat, lng, radiusM: Double }
    let id, title, description, address, kitPart: String
    let order: Int
    let scene: Camera
    let geo: Geo
    let audio: String?
}

enum TourMode { case explore, walk }
enum Panel: Identifiable {
    case list, stop(Stop)
    var id: String {
        switch self { case .list: return "list"; case .stop(let stop): return stop.id }
    }
}

@MainActor
final class Tour: NSObject, ObservableObject, @preconcurrency CLLocationManagerDelegate, AVSpeechSynthesizerDelegate, AVAudioPlayerDelegate {
    @Published private(set) var stops: [Stop] = []
    @Published var issue: String?
    @Published private(set) var mode: TourMode = .explore
    @Published private(set) var progress = ArrivalProgress()
    @Published private(set) var locationMessage = "Waiting for a location fix…"
    @Published var panel: Panel?
    @Published var focus: Stop?
    @Published var cameraRevision = 0
    @Published var narrating = false
    private let manager = CLLocationManager()
    private let speech = AVSpeechSynthesizer()
    private var audioPlayer: AVAudioPlayer?
    private var active = true
    private var queuedStop: Stop?
    private var presentedPanel: Panel?
    private var arrivalStopID: String?
    static let assets = Bundle.main.resourceURL!.appendingPathComponent("assets")

    override init() {
        super.init()
        do {
            let data = try Data(contentsOf: Self.assets.appendingPathComponent("waypoints.json"))
            let decoded = try JSONDecoder().decode([Stop].self, from: data).sorted { $0.order < $1.order }
            guard decoded.map(\.order) == Array(1...6),
                  decoded.allSatisfy({ $0.scene.position.count == 3 && $0.scene.lookAt.count == 3 }) else {
                throw CocoaError(.fileReadCorruptFile)
            }
            stops = decoded
        } catch { issue = "The bundled route could not be opened. \(error.localizedDescription)" }
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyBest
        manager.activityType = .fitness
        manager.distanceFilter = 3
        speech.delegate = self
    }

    var nextStop: Stop? { stops.indices.contains(progress.next) ? stops[progress.next] : nil }

    func setMode(_ newMode: TourMode) {
        guard newMode != mode else { return }
        mode = newMode
        overview()
        if mode == .walk && nextStop == nil { progress = ArrivalProgress() }
        updateLocation()
    }

    func setActive(_ value: Bool) {
        active = value
        if !value { silence() }
        updateLocation()
    }

    func overview() { focus = nil; cameraRevision += 1 }

    func showList() { present(.list) }

    private func present(_ newPanel: Panel) {
        presentedPanel = newPanel
        panel = newPanel
    }

    func select(_ stop: Stop) {
        focus = stop
        cameraRevision += 1
        if case .list = panel { queuedStop = stop; panel = nil }
        else { present(.stop(stop)) }
    }

    func dismissed() {
        silence()
        let dismissedPanel = presentedPanel
        presentedPanel = nil
        if let stop = queuedStop {
            queuedStop = nil
            present(.stop(stop))
            return
        }
        if case .stop(let stop) = dismissedPanel, stop.id == arrivalStopID {
            arrivalStopID = nil
            progress.dismiss()
            if nextStop == nil { overview(); updateLocation() }
        }
    }

    private func updateLocation() {
        guard active, mode == .walk, nextStop != nil else { manager.stopUpdatingLocation(); return }
        switch manager.authorizationStatus {
        case .notDetermined: manager.requestWhenInUseAuthorization()
        case .authorizedWhenInUse, .authorizedAlways:
            locationMessage = "Waiting for a location fix…"
            manager.startUpdatingLocation()
        default:
            manager.stopUpdatingLocation()
            locationMessage = "Location is off. Enable it in Settings or use Explore."
        }
    }

    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) { updateLocation() }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard active, mode == .walk, let nextStop, let fix = locations.last else { return }
        let distance = fix.distance(from: CLLocation(latitude: nextStop.geo.lat, longitude: nextStop.geo.lng))
        let age = Date().timeIntervalSince(fix.timestamp)
        guard (0...15).contains(age), (0...40).contains(fix.horizontalAccuracy) else {
            locationMessage = "Waiting for a more precise location…"
            return
        }
        locationMessage = "\(Int(distance.rounded())) m to \(nextStop.title)"
        guard progress.arrive(distance: distance, radius: nextStop.geo.radiusM,
                              accuracy: fix.horizontalAccuracy, age: age, count: stops.count,
                              sheetBusy: presentedPanel != nil) else { return }
        arrivalStopID = nextStop.id
        select(nextStop)
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        guard active, mode == .walk else { return }
        locationMessage = manager.authorizationStatus == .denied
            ? "Location is off. Enable it in Settings or use Explore." : "Searching for a location fix…"
    }

    func toggleNarration(_ stop: Stop) {
        if narrating { silence(); return }
        if let filename = stop.audio,
           let player = try? AVAudioPlayer(contentsOf: Self.assets.appendingPathComponent(filename)) {
            audioPlayer = player
            player.delegate = self
            if player.play() { narrating = true; return }
        }
        let utterance = AVSpeechUtterance(string: "\(stop.title). \(stop.description)")
        utterance.voice = AVSpeechSynthesisVoice(language: "en-US")
        speech.speak(utterance)
        narrating = true
    }

    func silence() {
        speech.stopSpeaking(at: .immediate)
        audioPlayer?.stop()
        audioPlayer = nil
        narrating = false
    }

    nonisolated func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didFinish utterance: AVSpeechUtterance) {
        Task { @MainActor in self.narrating = false }
    }

    nonisolated func audioPlayerDidFinishPlaying(_ player: AVAudioPlayer, successfully flag: Bool) {
        Task { @MainActor in self.narrating = false }
    }
}
