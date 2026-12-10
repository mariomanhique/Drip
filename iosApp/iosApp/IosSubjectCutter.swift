import UIKit
import Vision
import CoreImage
import Shared

final class IosSubjectCutter: SwiftSubjectCutter {
    func cut(uri: String, done: @escaping (String?) -> Void) {
        DispatchQueue.global(qos: .userInitiated).async {
            done(self.run(uri))
        }
    }

    private func run(_ uri: String) -> String? {
        guard #available(iOS 17.0, *),
              let path = URL(string: uri)?.path,
              let source = UIImage(contentsOfFile: path) else { return nil }
        let k = min(1.0, 1024.0 / max(source.size.width, source.size.height))
        let size = CGSize(width: source.size.width * k, height: source.size.height * k)
        let format = UIGraphicsImageRendererFormat.default()
        format.scale = 1
        let upright = UIGraphicsImageRenderer(size: size, format: format).image { _ in
            source.draw(in: CGRect(origin: .zero, size: size))
        }
        guard let cg = upright.cgImage else { return nil }
        let handler = VNImageRequestHandler(cgImage: cg, options: [:])
        let request = VNGenerateForegroundInstanceMaskRequest()
        do {
            try handler.perform([request])
            guard let obs = request.results?.first else { return nil }
            let buffer = try obs.generateMaskedImage(ofInstances: obs.allInstances, from: handler, croppedToInstancesExtent: true)
            let ci = CIImage(cvPixelBuffer: buffer)
            guard let out = CIContext().createCGImage(ci, from: ci.extent),
                  let data = UIImage(cgImage: out).pngData() else { return nil }
            let dir = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
            let file = dir.appendingPathComponent("sticker_\(Int(Date().timeIntervalSince1970 * 1000)).png")
            try data.write(to: file)
            return file.absoluteString
        } catch {
            return nil
        }
    }
}
