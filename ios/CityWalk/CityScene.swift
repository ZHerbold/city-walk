import SwiftUI
import RealityKit
import GLTFKit2

struct CityScene: UIViewRepresentable {
    var focus: Stop?
    var revision: Int
    @Binding var status: String?

    func makeCoordinator() -> Coordinator { Coordinator() }

    func makeUIView(context: Context) -> ARView {
        let view = ARView(frame: .zero, cameraMode: .nonAR, automaticallyConfigureSession: false)
        let rig = context.coordinator
        view.environment.background = .color(UIColor(red: 0.83, green: 0.90, blue: 0.87, alpha: 1))
        view.renderOptions.insert(.disableMotionBlur)
        rig.camera.camera.fieldOfViewInDegrees = 48
        rig.camera.camera.far = 1500
        rig.anchor.addChild(rig.camera)
        for (position, intensity) in [(SIMD3<Float>(-50, 80, 55), Float(2500)), (SIMD3<Float>(40, 35, -60), Float(900))] {
            let light = DirectionalLight()
            light.light.intensity = intensity
            light.look(at: .zero, from: position, relativeTo: nil)
            rig.anchor.addChild(light)
        }
        view.scene.addAnchor(rig.anchor)
        view.addGestureRecognizer(UIPanGestureRecognizer(target: rig, action: #selector(Coordinator.pan(_:))))
        view.addGestureRecognizer(UIPinchGestureRecognizer(target: rig, action: #selector(Coordinator.pinch(_:))))
        rig.task = Task { @MainActor in
            do {
                let city = try await GLTFRealityKitLoader.load(from: Tour.assets.appendingPathComponent("city.glb"))
                guard !Task.isCancelled else { return }
                rig.anchor.addChild(city)
                let bounds = city.visualBounds(relativeTo: nil)
                rig.center = bounds.center
                rig.center.y = max(0, bounds.min.y) + bounds.extents.y * 0.25
                rig.span = max(bounds.extents.x, bounds.extents.z)
                rig.setFocus(rig.currentFocus, animated: false)
                status = nil
            } catch { status = "Could not open the bundled 3D city. \(error.localizedDescription)" }
        }
        return view
    }

    func updateUIView(_ view: ARView, context: Context) {
        let rig = context.coordinator
        guard rig.revision != revision else { return }
        rig.revision = revision
        rig.setFocus(focus, animated: !UIAccessibility.isReduceMotionEnabled)
    }

    static func dismantleUIView(_ view: ARView, coordinator: Coordinator) { coordinator.task?.cancel() }

    @MainActor final class Coordinator: NSObject {
        let camera = PerspectiveCamera()
        let anchor = AnchorEntity(world: .zero)
        var center = SIMD3<Float>.zero
        var span: Float = 140
        var target = SIMD3<Float>.zero
        var currentFocus: Stop?
        var revision = -1
        var task: Task<Void, Never>?
        var radius: Float = 150, yaw: Float = 0.55, pitch: Float = 0.65

        func setFocus(_ stop: Stop?, animated: Bool) {
            currentFocus = stop
            if let scene = stop?.scene {
                target = SIMD3(scene.lookAt[0], scene.lookAt[1], scene.lookAt[2])
                let d = SIMD3(scene.position[0], scene.position[1], scene.position[2]) - target
                radius = max(1, simd_length(d))
                yaw = atan2(d.x, d.z)
                pitch = asin(max(-1, min(1, d.y / radius)))
            } else {
                target = center
                radius = max(20, span * 1.55)
                yaw = 0.47
                pitch = 0.66
            }
            positionCamera(animated: animated)
        }

        func positionCamera(animated: Bool) {
            let offset = radius * SIMD3(sin(yaw)*cos(pitch), sin(pitch), cos(yaw)*cos(pitch))
            let oriented = Entity()
            oriented.look(at: target, from: target + offset, relativeTo: nil)
            camera.stopAllAnimations()
            if animated { camera.move(to: oriented.transform, relativeTo: anchor, duration: 0.45, timingFunction: .easeInOut) }
            else { camera.transform = oriented.transform }
        }

        @objc func pan(_ gesture: UIPanGestureRecognizer) {
            let delta = gesture.translation(in: gesture.view)
            yaw -= Float(delta.x) * 0.007
            pitch = max(0.06, min(1.45, pitch + Float(delta.y) * 0.006))
            gesture.setTranslation(.zero, in: gesture.view)
            positionCamera(animated: false)
        }

        @objc func pinch(_ gesture: UIPinchGestureRecognizer) {
            radius = max(3, min(span*3, radius / Float(gesture.scale)))
            gesture.scale = 1
            positionCamera(animated: false)
        }
    }
}
