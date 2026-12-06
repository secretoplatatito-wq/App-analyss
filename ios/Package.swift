// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "AppAnalysisKit",
    platforms: [
        .iOS(.v16),
        .macOS(.v13),
    ],
    products: [
        .library(
            name: "AppAnalysisKit",
            targets: ["AppAnalysisKit"]
        ),
    ],
    targets: [
        .target(
            name: "AppAnalysisKit",
            path: "Sources/AppAnalysisKit"
        ),
        .testTarget(
            name: "AppAnalysisKitTests",
            dependencies: ["AppAnalysisKit"],
            path: "Tests/AppAnalysisKitTests"
        ),
    ]
)
