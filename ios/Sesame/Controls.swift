import SwiftUI

private struct RoundButton: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.title3)
            .frame(width: 46, height: 46)
            .background(.black.opacity(configuration.isPressed ? 0.6 : 0.32), in: Circle())
            .overlay(Circle().stroke(.white.opacity(0.25)))
    }
}

struct Header: View {
    let savedOnly: Bool
    let canBrowse: Bool
    let showGallery: () -> Void
    let select: (Bool) -> Void

    var body: some View {
        HStack(spacing: 8) {
            ZStack {
                Capsule().frame(width: 10, height: 22).rotationEffect(.degrees(-29)).offset(x: -8, y: -4)
                Capsule().frame(width: 10, height: 20).rotationEffect(.degrees(30)).offset(x: 7, y: -7)
                Capsule().frame(width: 10, height: 21).rotationEffect(.degrees(61)).offset(x: 6, y: 8)
            }
            .foregroundStyle(.yellow)
            .frame(width: 46)
            .accessibilityHidden(true)
            Spacer(minLength: 0)
            ForEach([false, true], id: \.self) { saved in
                Button { select(saved) } label: {
                    Text(saved ? "Saved" : "Discover")
                        .font(.headline)
                        .foregroundStyle(.white.opacity(savedOnly == saved ? 1 : 0.8))
                        .frame(minHeight: 46)
                        .padding(.horizontal, 4)
                        .overlay(alignment: .bottom) {
                            if savedOnly == saved { Capsule().fill(.yellow).frame(width: 26, height: 3) }
                        }
                }
                .accessibilityAddTraits(savedOnly == saved ? .isSelected : [])
                .accessibilityIdentifier(saved ? "sesame.tabs.saved" : "sesame.tabs.discover")
            }
            Spacer(minLength: 0)
            Button("Gallery", systemImage: "square.grid.2x2", action: showGallery)
                .buttonStyle(RoundButton())
                .labelStyle(.iconOnly)
                .disabled(!canBrowse)
                .accessibilityIdentifier("sesame.gallery.open")
        }
        .padding(.horizontal, 12)
        .padding(.top, 6)
        .shadow(radius: 4)
    }
}

// Resolve the same 11 by 5 samples as Android, using the already loaded SwiftUI image.
struct PhotoContrast: Equatable {
    let image: Image?
    let frame: CGRect
    enum Mode { case fit, fill, thumbnail }
    let mode: Mode

    static var feedGradient: LinearGradient {
        LinearGradient(colors: [.black.opacity(0.55), .clear, .clear, .black.opacity(0.75)],
                       startPoint: .top, endPoint: .bottom)
    }

    @MainActor
    func color(behind label: CGRect) -> Color {
        guard let image, !frame.isEmpty, !label.isEmpty else { return .white }
        let columns = 11, rows = 5
        guard let space = CGColorSpace(name: CGColorSpace.sRGB),
              let context = CGContext(data: nil, width: columns, height: rows, bitsPerComponent: 8,
                                      bytesPerRow: columns * 4, space: space,
                                      bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue),
              let data = context.data else { return .white }

        let renderer = ImageRenderer(content: image.resizable()
            .aspectRatio(contentMode: mode == .fit ? .fit : .fill)
            .frame(width: frame.width, height: frame.height)
            .clipped()
            .background(.black)
            .overlay { if mode != .thumbnail { Self.feedGradient } })
        // The bitmap context starts at the lower left. Only render the label's rectangle.
        context.scaleBy(x: CGFloat(columns) / label.width, y: CGFloat(rows) / label.height)
        context.translateBy(x: frame.minX - label.minX, y: label.maxY - frame.maxY)
        renderer.render { _, draw in draw(context) }

        let pixels = data.assumingMemoryBound(to: UInt8.self)
        func linear(_ byte: UInt8) -> Double {
            let c = Double(byte) / 255
            return c <= 0.04045 ? c / 12.92 : pow((c + 0.055) / 1.055, 2.4)
        }
        var light = 0
        for i in stride(from: 0, to: rows * columns * 4, by: 4) {
            let luminance = 0.2126 * linear(pixels[i]) + 0.7152 * linear(pixels[i + 1])
                + 0.0722 * linear(pixels[i + 2])
            if luminance > 0.17913 { light += 1 }
        }
        return light > rows * columns / 2 ? .black : .white
    }
}

private struct PhotoLabel: ViewModifier {
    let background: PhotoContrast
    @State private var bounds = CGRect.zero
    @State private var color = Color.white

    private struct Sample: Equatable {
        let background: PhotoContrast
        let bounds: CGRect
    }

    func body(content: Content) -> some View {
        content
            .foregroundStyle(color)
            .shadow(color: color == .black ? .white.opacity(0.3) : .black.opacity(0.33), radius: 4)
            .onGeometryChange(for: CGRect.self) { $0.frame(in: .named("photoSurface")) } action: { bounds = $0 }
            .task(id: Sample(background: background, bounds: bounds)) {
                color = background.color(behind: bounds)
            }
    }
}

struct Caption: View {
    let background: PhotoContrast
    let photo: Photo
    let saved: Bool
    @Binding var fit: Bool
    let toggle: () -> Void

    var body: some View {
        HStack(spacing: 8) {
            VStack(alignment: .leading, spacing: 6) {
                Text(photo.title).font(.title.bold())
                    .accessibilityIdentifier("sesame.photo.title")
                Label(photo.location, systemImage: "mappin.and.ellipse").labelStyle(.titleAndIcon).font(.subheadline)
                    .accessibilityIdentifier("sesame.photo.location")
            }
            .modifier(PhotoLabel(background: background))
            Spacer(minLength: 0)
            Button(fit ? "Fill screen" : "Fit entire photo",
                   systemImage: fit ? "arrow.up.left.and.arrow.down.right" : "arrow.down.right.and.arrow.up.left") {
                fit.toggle()
            }
            .accessibilityIdentifier("sesame.photo.fit")
            Button(saved ? "Remove from Saved" : "Save photo", systemImage: saved ? "heart.fill" : "heart", action: toggle)
                .foregroundStyle(saved ? .yellow : .white)
                .accessibilityIdentifier("sesame.photo.save")
        }
        .buttonStyle(RoundButton())
        .labelStyle(.iconOnly)
    }
}

struct Filmstrip: View {
    let photos: [Photo]
    let active: String
    let jump: (String) -> Void

    var body: some View {
        ScrollViewReader { proxy in
            ScrollView(.horizontal) {
                HStack(spacing: 5) {
                    ForEach(photos) { photo in
                        Button { jump(photo.id) } label: {
                            Thumbnail(photo: photo)
                                .frame(width: 40, height: 52)
                                .clipShape(.rect(cornerRadius: 8))
                                .opacity(active == photo.id ? 1 : 0.7)
                                .padding(3)
                                .overlay {
                                    if active == photo.id {
                                        RoundedRectangle(cornerRadius: 10).stroke(.white, lineWidth: 2)
                                    }
                                }
                        }
                        .accessibilityLabel(photo.title)
                        .accessibilityIdentifier("sesame.strip.\(photo.id)")
                        .accessibilityAddTraits(active == photo.id ? .isSelected : [])
                        .id(photo.id)
                    }
                }.padding(2)
            }
            .scrollIndicators(.hidden)
            .onChange(of: active, initial: true) { _, id in proxy.scrollTo(id, anchor: .center) }
        }
        .fixedSize(horizontal: false, vertical: true)
    }
}

struct Thumbnail: View {
    let photo: Photo
    var showTitle = false

    var body: some View {
        Color.gray.opacity(0.3).overlay {
            AsyncImage(url: photo.previewURL) { phase in
                Color.clear.overlay {
                    if let image = phase.image {
                        image.resizable().scaledToFill()
                    } else {
                        ProgressView()
                    }
                }
                .overlay {
                    if showTitle {
                        GeometryReader { proxy in
                            Text(photo.title).font(.headline)
                                .modifier(PhotoLabel(background: PhotoContrast(
                                    image: phase.image, frame: CGRect(origin: .zero, size: proxy.size), mode: .thumbnail)))
                                .padding(10)
                                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomLeading)
                        }
                    }
                }
                .coordinateSpace(.named("photoSurface"))
            }
        }
        .clipped()
    }
}

struct Gallery: View {
    let photos: [Photo]
    let select: (String) -> Void
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ScrollView {
                HStack(alignment: .top, spacing: 10) {
                    ForEach([0, 1], id: \.self) { column in
                        LazyVStack(spacing: 10) {
                            ForEach(photos.enumerated().filter { $0.offset % 2 == column }, id: \.element.id) { index, photo in
                                Button { select(photo.id) } label: {
                                    Thumbnail(photo: photo, showTitle: true)
                                        .aspectRatio(index % 3 == 0 ? 0.85 : 1.2, contentMode: .fit)
                                        .clipShape(.rect(cornerRadius: 12))
                                }
                                .buttonStyle(.plain)
                                .accessibilityLabel(photo.title)
                                .accessibilityIdentifier("sesame.gallery.\(photo.id)")
                            }
                        }
                    }
                }
                .padding()
            }
            .navigationTitle("Gallery")
            .toolbar {
                Button("Close", systemImage: "xmark") { dismiss() }
                    .accessibilityIdentifier("sesame.gallery.close")
            }
        }
    }
}

struct ServerPrompt: View {
    let previous: URL?
    let connect: (URL) -> Void
    @State private var address = ""

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                Text(previous == nil ? "Connect to your Mac" : "Photos unavailable")
                    .font(.title2.bold())
                    .accessibilityIdentifier("sesame.feed.status")
                #if targetEnvironment(simulator)
                Text("Run npm start on your Mac, then retry the connection.")
                #else
                Text("Use the same Wi-Fi as your Mac. In Terminal, start the server with npm run ios:server and enter the address it prints.")
                #endif
                TextField("Server address", text: $address, prompt: Text("192.168.1.20:8787"))
                    .textFieldStyle(.roundedBorder)
                    .keyboardType(.URL)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .submitLabel(.go)
                    .onSubmit(submit)
                    .accessibilityIdentifier("sesame.server.address")
                Button(previous == nil ? "Connect" : "Retry", action: submit)
                    .buttonStyle(.borderedProminent)
                    .controlSize(.large)
                    .disabled(Catalog.localServer(address) == nil)
                    .accessibilityIdentifier("sesame.feed.retry")
            }
            .multilineTextAlignment(.center)
            .frame(maxWidth: 420)
            .padding()
            .frame(maxWidth: .infinity)
        }
        .defaultScrollAnchor(.center)
        .padding(.top, 58)
        .onAppear { address = previous?.absoluteString ?? "" }
    }

    private func submit() {
        if let url = Catalog.localServer(address) { connect(url) }
    }
}
