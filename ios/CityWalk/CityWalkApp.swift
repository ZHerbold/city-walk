import SwiftUI

private let ink = Color(red: 0.075, green: 0.16, blue: 0.14)
private let paper = Color(red: 0.97, green: 0.96, blue: 0.92)
private let orange = Color(red: 0.80, green: 0.27, blue: 0.12)
private let mint = Color(red: 0.8, green: 0.93, blue: 0.79)

@main struct CityWalkApp: App {
    @StateObject private var tour = Tour()
    @Environment(\.scenePhase) private var phase
    var body: some Scene {
        WindowGroup {
            TourHome().environmentObject(tour)
                .onChange(of: phase) { _, phase in tour.setActive(phase == .active) }
        }
    }
}

private struct Caption: View {
    let text: String
    init(_ text: String) { self.text = text }
    var body: some View {
        Text(text.uppercased()).font(.caption.monospaced().weight(.semibold)).tracking(0.7)
    }
}

private struct NumberMark: View {
    var number: Int
    var selected: Bool = false
    var body: some View {
        Text(String(format: "%02d", number))
            .font(.system(.subheadline, design: .rounded, weight: .bold))
            .foregroundStyle(selected ? .white : ink)
            .frame(width: 34, height: 34)
            .background(selected ? orange : paper, in: Circle())
            .overlay(Circle().stroke(selected ? orange : ink.opacity(0.35), lineWidth: 1))
    }
}

struct TourHome: View {
    @EnvironmentObject var tour: Tour
    @State private var status: String? = "Opening the city…"
    @State private var showMap = false

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Caption("New York City")
                    Spacer()
                    Image(systemName: "location.north.line.fill")
                    Caption("Brooklyn")
                }
                .foregroundStyle(mint)
                Text("City Walk").font(.system(size: 48, weight: .bold, design: .serif))
                    .foregroundStyle(.white).accessibilityAddTraits(.isHeader)
                Text("Brooklyn Heights & DUMBO").font(.headline.weight(.regular)).foregroundStyle(.white)
                    .padding(.bottom, 10)
                HStack(spacing: 8) {
                    modeButton(.explore, "Explore", "view.3d")
                    modeButton(.walk, "Walk", "figure.walk")
                }
            }.padding(.horizontal, 20).padding(.vertical, 12)
                .background(ink, ignoresSafeAreaEdges: [])
            ZStack(alignment: .topTrailing) {
                CityScene(focus: tour.focus, revision: tour.cameraRevision, status: $status)
                    .accessibilityLabel("Three-dimensional city, \(tour.focus?.title ?? "whole route")")
                    .accessibilityHidden(showMap)
                if showMap { RouteDiagram().environmentObject(tour) }
                if let status, !showMap {
                    Text(status).font(.callout).padding(10)
                        .background(paper, in: RoundedRectangle(cornerRadius: 8))
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
                Button {
                    showMap.toggle()
                } label: {
                    Label(showMap ? "3D city" : "Map", systemImage: showMap ? "view.3d" : "map")
                        .font(.subheadline.weight(.semibold)).padding(.horizontal, 13).frame(minHeight: 44)
                }.background(paper, in: Capsule()).padding(12)
            }.frame(maxWidth: .infinity, maxHeight: .infinity).clipped()
            VStack(alignment: .leading, spacing: 9) {
                HStack {
                    Caption(tour.mode == .walk ? "Walk · \(tour.progress.next)/6 visited" : "1.5 km  ·  20 min")
                    Spacer()
                    Button { tour.showList() } label: {
                        Label("Stops", systemImage: "list.bullet").font(.subheadline.weight(.semibold)).frame(minHeight: 44)
                    }.accessibilityIdentifier("routeList")
                }
                Text(headline).font(.title2.bold()).accessibilityAddTraits(.isHeader)
                Text(detail).font(.subheadline).foregroundStyle(ink.opacity(0.8))
                HStack(spacing: 0) {
                    ForEach(tour.stops) { stop in
                        Button { tour.select(stop) } label: {
                            NumberMark(number: stop.order, selected: stop.id == (tour.focus?.id ?? (tour.mode == .walk ? tour.nextStop?.id : nil)))
                                .frame(maxWidth: .infinity, minHeight: 44)
                        }.accessibilityLabel("Stop \(stop.order), \(stop.title)")
                    }
                }
                if let issue = tour.issue { Text(issue).foregroundStyle(orange) }
            }.padding(.horizontal, 20).padding(.bottom, 8)
        }
        .preferredColorScheme(.light).foregroundStyle(ink).tint(ink).buttonStyle(.plain)
        .background(paper)
        .sheet(item: $tour.panel, onDismiss: tour.dismissed) { panel in
            Group {
                switch panel {
                case .list: StopList()
                case .stop(let stop): StopDetail(stop: stop, showMap: $showMap)
                }
            }
            .environmentObject(tour).presentationDragIndicator(.visible)
            .presentationDetents([.medium, .large]).presentationBackground(paper)
            .foregroundStyle(ink).tint(ink)
        }
    }

    private var headline: String {
        if tour.mode == .walk { return tour.nextStop.map { "Next · \($0.title)" } ?? "Walk complete" }
        return tour.focus?.title ?? "Explore the six stops"
    }
    private var detail: String {
        if tour.mode == .walk { return tour.nextStop == nil ? "You’ve visited all six stops." : tour.locationMessage }
        return showMap ? "Tap a numbered stop to read its story." : "Drag to orbit, pinch to zoom, or choose a stop."
    }

    private func modeButton(_ mode: TourMode, _ name: String, _ symbol: String) -> some View {
        let active = tour.mode == mode
        return Button { tour.setMode(mode) } label: {
            Label(name, systemImage: symbol).font(.headline)
                .frame(maxWidth: .infinity, minHeight: 44)
                .foregroundStyle(active ? ink : .white)
                .background(active ? mint : .clear, in: RoundedRectangle(cornerRadius: 10))
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(mint.opacity(0.48)))
        }.accessibilityAddTraits(active ? .isSelected : [])
    }
}

private struct RouteDiagram: View {
    @EnvironmentObject var tour: Tour
    var body: some View {
        GeometryReader { proxy in
            let lat = tour.stops.map(\.geo.lat), lon = tour.stops.map(\.geo.lng)
            let minLat = lat.min() ?? 0, minLon = lon.min() ?? 0
            let dx = max((lon.max() ?? 0) - minLon, 0.00001) * cos(minLat * .pi / 180)
            let dy = max((lat.max() ?? 0) - minLat, 0.00001)
            let scale = min((proxy.size.width - 78) / dx, (proxy.size.height - 112) / dy)
            let points = tour.stops.map { stop in
                CGPoint(x: (proxy.size.width - dx*scale)/2 + (stop.geo.lng-minLon)*cos(minLat * .pi / 180)*scale,
                        y: 16 + (proxy.size.height + dy*scale)/2 - (stop.geo.lat-minLat)*scale)
            }
            ZStack(alignment: .topLeading) {
                paper
                Canvas { ctx, size in
                    var grid = Path()
                    for x in stride(from: 0.0, through: size.width, by: 24) {
                        grid.move(to: .init(x: x, y: 0)); grid.addLine(to: .init(x: x, y: size.height))
                    }
                    for y in stride(from: 0.0, through: size.height, by: 24) {
                        grid.move(to: .init(x: 0, y: y)); grid.addLine(to: .init(x: size.width, y: y))
                    }
                    ctx.stroke(grid, with: .color(ink.opacity(0.07)))
                    var line = Path()
                    line.addLines(points)
                    ctx.stroke(line, with: .color(orange), style: StrokeStyle(lineWidth: 3, lineCap: .round, dash: [5, 5]))
                }
                Caption("Route diagram · N ↑").padding(14)
                ForEach(Array(tour.stops.enumerated()), id: \.element.id) { index, stop in
                    Button { tour.select(stop) } label: {
                        NumberMark(number: stop.order, selected: tour.focus?.id == stop.id).frame(width: 44, height: 44)
                    }.accessibilityLabel("Map stop \(stop.order), \(stop.title)").position(points[index])
                }
            }
        }
    }
}

private struct StopList: View {
    @EnvironmentObject var tour: Tour
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                Text("Tour stops").font(.largeTitle.bold()).padding(.bottom, 12)
                ForEach(tour.stops) { stop in
                    Button { tour.select(stop) } label: {
                        HStack(alignment: .center, spacing: 12) {
                            NumberMark(number: stop.order)
                            VStack(alignment: .leading, spacing: 4) {
                                Text(stop.title).font(.headline)
                                Text(stop.address).font(.caption)
                            }
                            Spacer()
                            Image(systemName: "chevron.right")
                        }.padding(.vertical, 10).contentShape(Rectangle())
                    }.buttonStyle(.plain).accessibilityIdentifier("stop-\(stop.order)")
                    Divider()
                }
            }.padding(22)
        }.padding(.top, 8)
    }
}

private struct StopDetail: View {
    let stop: Stop
    @Binding var showMap: Bool
    @EnvironmentObject var tour: Tour
    @Environment(\.dismiss) var dismiss
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                HStack {
                    Caption("Stop \(String(format: "%02d", stop.order)) of 06")
                    Spacer()
                    Button { dismiss() } label: { Image(systemName: "xmark").frame(width: 44, height: 44) }
                        .accessibilityLabel("Close stop").accessibilityIdentifier("dismissStop")
                }
                Text(stop.title).font(.system(.largeTitle, design: .serif, weight: .bold))
                Label(stop.address, systemImage: "mappin.and.ellipse").font(.subheadline).foregroundStyle(ink.opacity(0.8))
                Divider()
                Text(stop.description).font(.body).lineSpacing(4)
                Button { tour.toggleNarration(stop) } label: {
                    Label(tour.narrating ? "Stop narration" : "Listen to this stop", systemImage: tour.narrating ? "stop.fill" : "speaker.wave.2")
                        .font(.headline).padding(.horizontal, 16).frame(minHeight: 46)
                        .foregroundStyle(.white).background(ink, in: Capsule())
                }.accessibilityIdentifier("narration")
                if stop.order == 6 {
                    Button { showMap = false; tour.overview(); dismiss() } label: {
                        Label("View whole route in 3D", systemImage: "view.3d").frame(minHeight: 44)
                    }.accessibilityIdentifier("overview")
                    ShareLink(item: "City Walk · Brooklyn Heights & DUMBO\n" + tour.stops.map { "\($0.order). \($0.title) — \($0.address)" }.joined(separator: "\n")) {
                        Label("Share this route", systemImage: "square.and.arrow.up").frame(minHeight: 44)
                    }.accessibilityIdentifier("shareRoute")
                }
            }.padding(22).frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}
