import SwiftUI

@main
struct SesameApp: App {
    var body: some Scene {
        WindowGroup {
            Browser()
                .preferredColorScheme(.dark)
                .tint(.yellow)
        }
    }
}

struct Photo: Identifiable, Decodable {
    let id, title, location, alt, image, thumbnail: String

    static let server = URL(string: "http://localhost:8787")!
    var fullURL: URL { Self.server.appending(path: image) }
    var previewURL: URL { Self.server.appending(path: thumbnail) }
}

struct Catalog: Decodable {
    let photos: [Photo]

    static func load() async throws -> [Photo] {
        let request = URLRequest(url: Photo.server.appending(path: "api/photos"), timeoutInterval: 10)
        let (data, response) = try await URLSession.shared.data(for: request)
        guard (response as? HTTPURLResponse)?.statusCode == 200 else {
            throw URLError(.badServerResponse)
        }
        return try JSONDecoder().decode(Catalog.self, from: data).photos
    }
}

struct Browser: View {
    @State private var photos: [Photo]?
    @State private var retry = 0
    @State private var failed = false
    @State private var savedOnly = false
    @State private var favorites = Set(UserDefaults.standard.stringArray(forKey: "saved") ?? [])
    @State private var currentID: String?
    @State private var discoveryID: String?
    @State private var gallery = false
    @State private var fit = false
    @Environment(\.verticalSizeClass) private var verticalSize

    private var selection: [Photo] {
        let all = photos ?? []
        return savedOnly ? all.filter { favorites.contains($0.id) } : all
    }

    var body: some View {
        let items = selection
        let active = items.first { $0.id == currentID } ?? items.first
        ZStack {
            Color.black.ignoresSafeArea()
            if let active {
                ScrollView(.vertical) {
                    LazyVStack(spacing: 0) {
                        ForEach(items) { photo in
                            PhotoPage(photo: photo, fit: fit)
                                .containerRelativeFrame([.horizontal, .vertical])
                        }
                    }
                    .scrollTargetLayout()
                }
                .scrollPosition(id: $currentID)
                .scrollTargetBehavior(.paging)
                .scrollIndicators(.hidden)
                .ignoresSafeArea()
                .accessibilityIdentifier("sesame.feed.pages")

                LinearGradient(colors: [.black.opacity(0.55), .clear, .clear, .black.opacity(0.75)],
                               startPoint: .top, endPoint: .bottom)
                    .ignoresSafeArea()
                    .allowsHitTesting(false)

                VStack(spacing: 12) {
                    Spacer()
                    Caption(photo: active, saved: favorites.contains(active.id), fit: $fit) {
                        toggle(active, in: items)
                    }
                    if verticalSize != .compact {
                        Filmstrip(photos: items, active: active.id) { currentID = $0 }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 10)
            } else if savedOnly {
                ContentUnavailableView {
                    Label("No saved photos", systemImage: "heart")
                } description: {
                    Text("Tap the heart on a photo to keep it here.")
                }
                .accessibilityIdentifier("sesame.library.empty")
            } else if failed || photos != nil {
                VStack {
                    Text(failed ? "Photos unavailable" : "No photos yet")
                        .accessibilityIdentifier("sesame.feed.status")
                    Button("Retry") { retry += 1 }
                        .frame(minHeight: 44)
                        .accessibilityIdentifier("sesame.feed.retry")
                }
            } else {
                ProgressView("Loading photos…").accessibilityIdentifier("sesame.feed.loading")
            }
        }
        .overlay(alignment: .top) {
            Header(savedOnly: savedOnly, canBrowse: !items.isEmpty, showGallery: { gallery = true }) { saved in
                guard saved != savedOnly else { return }
                if saved { discoveryID = active?.id }
                savedOnly = saved
                currentID = saved ? selection.first?.id : discoveryID
            }
        }
        .sheet(isPresented: $gallery) {
            Gallery(photos: items) { id in
                currentID = id
                gallery = false
            }
        }
        .task(id: retry) {
            failed = false
            photos = nil
            do {
                let result = try await Catalog.load()
                photos = result
                currentID = result.first?.id
            } catch {
                if !Task.isCancelled { failed = true }
            }
        }
    }

    private func toggle(_ photo: Photo, in items: [Photo]) {
        if !favorites.insert(photo.id).inserted {
            favorites.remove(photo.id)
            if savedOnly, let index = items.firstIndex(where: { $0.id == photo.id }) {
                let remaining = selection
                currentID = remaining.isEmpty ? nil : remaining[min(index, remaining.count - 1)].id
            }
        }
        UserDefaults.standard.set(Array(favorites), forKey: "saved")
    }
}

struct PhotoPage: View {
    let photo: Photo
    let fit: Bool
    @State private var retry = 0

    var body: some View {
        Color.black.overlay {
            AsyncImage(url: photo.fullURL) { phase in
                switch phase {
                case .success(let image):
                    image.resizable().aspectRatio(contentMode: fit ? .fit : .fill)
                        .accessibilityLabel(photo.alt)
                        .accessibilityIdentifier("sesame.photo.\(photo.id)")
                case .failure:
                    Button("Retry photo") { retry += 1 }
                        .buttonStyle(.bordered)
                        .accessibilityIdentifier("sesame.retry.\(photo.id)")
                default:
                    ProgressView()
                }
            }
            .id(retry)
        }
        .clipped()
    }
}
