import Network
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

struct Photo: Identifiable {
    let id, title, location, alt: String
    let fullURL, previewURL: URL
}

struct Catalog: Decodable {
    private struct Entry: Decodable {
        let id, title, location, alt, image, thumbnail: String
    }
    private let photos: [Entry]

    static let addressKey = "sesame.photoServer"

    static var initialServer: URL? {
        #if targetEnvironment(simulator)
        return URL(string: "http://127.0.0.1:8787")
        #else
        return UserDefaults.standard.string(forKey: addressKey).flatMap(localServer)
        #endif
    }

    static func localServer(_ input: String) -> URL? {
        let text = input.trimmingCharacters(in: .whitespacesAndNewlines)
        let address = text.contains("://") ? text : "http://" + text
        guard var parts = URLComponents(string: address), parts.scheme == "http",
              parts.user == nil, parts.password == nil, parts.query == nil, parts.fragment == nil,
              parts.path.isEmpty || parts.path == "/",
              let host = parts.host, let ip = IPv4Address(host),
              (1...65535).contains(parts.port ?? 8787) else { return nil }
        let bytes = ip.rawValue
        guard bytes[0] == 10 || (bytes[0] == 192 && bytes[1] == 168)
                || (bytes[0] == 172 && (16...31).contains(bytes[1]))
                || host == "127.0.0.1" else { return nil }
        parts.port = parts.port ?? 8787
        return parts.url
    }

    static func load(from server: URL) async throws -> [Photo] {
        let request = URLRequest(url: server.appending(path: "api/photos"), timeoutInterval: 10)
        let (data, response) = try await URLSession.shared.data(for: request)
        guard (response as? HTTPURLResponse)?.statusCode == 200 else {
            throw URLError(.badServerResponse)
        }
        return try JSONDecoder().decode(Catalog.self, from: data).photos.map { entry in
            Photo(id: entry.id, title: entry.title, location: entry.location, alt: entry.alt,
                  fullURL: server.appending(path: entry.image),
                  previewURL: server.appending(path: entry.thumbnail))
        }
    }
}

struct Browser: View {
    @State private var photos: [Photo]?
    @State private var server = Catalog.initialServer
    @State private var retry = 0
    @State private var failed = false
    @State private var savedOnly = false
    @State private var favorites = Set(UserDefaults.standard.stringArray(forKey: "saved") ?? [])
    @State private var currentID: String?
    @State private var discoveryID: String?
    @State private var gallery = false
    @State private var fit = false
    @State private var displayedImage: Image?
    @State private var photoFrame = CGRect.zero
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
                            PhotoPage(photo: photo, fit: fit, active: photo.id == active.id)
                                .containerRelativeFrame([.horizontal, .vertical])
                        }
                    }
                    .scrollTargetLayout()
                }
                .onPreferenceChange(ActiveImage.self) { displayedImage = $0 }
                .scrollPosition(id: $currentID)
                .scrollTargetBehavior(.paging)
                .scrollIndicators(.hidden)
                .ignoresSafeArea()
                .accessibilityIdentifier("sesame.feed.pages")

                PhotoContrast.feedGradient
                    .onGeometryChange(for: CGRect.self) { $0.frame(in: .named("photoSurface")) } action: { photoFrame = $0 }
                    .ignoresSafeArea()
                    .allowsHitTesting(false)

                VStack(spacing: 12) {
                    Spacer()
                    Caption(background: PhotoContrast(image: displayedImage, frame: photoFrame, mode: fit ? .fit : .fill),
                            photo: active, saved: favorites.contains(active.id), fit: $fit) {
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
            } else if server == nil || failed {
                ServerPrompt(previous: server) { url in
                    server = url
                    retry += 1
                }
            } else if photos != nil {
                VStack {
                    Text("No photos yet")
                        .accessibilityIdentifier("sesame.feed.status")
                    Button("Retry") { retry += 1 }
                        .frame(minHeight: 44)
                        .accessibilityIdentifier("sesame.feed.retry")
                }
            } else {
                ProgressView("Loading photos…").accessibilityIdentifier("sesame.feed.loading")
            }
        }
        .coordinateSpace(.named("photoSurface"))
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
            guard let server else { return }
            failed = false
            photos = nil
            do {
                let result = try await Catalog.load(from: server)
                try Task.checkCancellation()
                UserDefaults.standard.set(server.absoluteString, forKey: Catalog.addressKey)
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

private struct ActiveImage: PreferenceKey {
    static let defaultValue: Image? = nil

    static func reduce(value: inout Image?, nextValue: () -> Image?) {
        if let image = nextValue() { value = image }
    }
}

struct PhotoPage: View {
    let photo: Photo
    let fit: Bool
    let active: Bool
    @State private var retry = 0

    var body: some View {
        Color.black.overlay {
            AsyncImage(url: photo.fullURL) { phase in
                switch phase {
                case .success(let image):
                    image.resizable().aspectRatio(contentMode: fit ? .fit : .fill)
                        .preference(key: ActiveImage.self, value: active ? image : nil)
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
