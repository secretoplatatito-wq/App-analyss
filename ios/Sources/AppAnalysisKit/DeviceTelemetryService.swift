import Foundation
import Network
#if canImport(UIKit)
import UIKit
#endif

public struct IOSTelemetrySnapshot: Sendable {
    public let totalMemoryBytes: UInt64
    public let appMemoryFootprintBytes: UInt64
    public let freeStorageBytes: Int64
    public let totalStorageBytes: Int64
    public let thermalStateLabel: String
    public let batteryPercent: Int?
    public let batteryStateLabel: String
    public let networkInterface: String

    public init(
        totalMemoryBytes: UInt64,
        appMemoryFootprintBytes: UInt64,
        freeStorageBytes: Int64,
        totalStorageBytes: Int64,
        thermalStateLabel: String,
        batteryPercent: Int?,
        batteryStateLabel: String,
        networkInterface: String
    ) {
        self.totalMemoryBytes = totalMemoryBytes
        self.appMemoryFootprintBytes = appMemoryFootprintBytes
        self.freeStorageBytes = freeStorageBytes
        self.totalStorageBytes = totalStorageBytes
        self.thermalStateLabel = thermalStateLabel
        self.batteryPercent = batteryPercent
        self.batteryStateLabel = batteryStateLabel
        self.networkInterface = networkInterface
    }
}

/// Lightweight iOS companion telemetry service.
/// Note: iOS sandboxing restricts third-party per-app process termination and sysfs battery cycle counters;
/// Android remains the primary target for deep root/UsageStats/BatteryHealth diagnostics.
public final class DeviceTelemetryService {
    public init() {}

    public func captureSnapshot(networkInterface: String = "Wi-Fi") -> IOSTelemetrySnapshot {
        let processInfo = ProcessInfo.processInfo
        let totalMem = processInfo.physicalMemory
        let appFootprint = Self.currentTaskMemoryBytes()

        let storage = Self.readStorageCapacity()
        let thermalLabel: String
        switch processInfo.thermalState {
        case .nominal: thermalLabel = "Nominal"
        case .fair: thermalLabel = "Fair"
        case .serious: thermalLabel = "Serious"
        case .critical: thermalLabel = "Critical"
        @unknown default: thermalLabel = "Unknown"
        }

        var batteryPct: Int? = nil
        var batteryState = "Unavailable"
        #if canImport(UIKit) && os(iOS)
        UIDevice.current.isBatteryMonitoringEnabled = true
        let level = UIDevice.current.batteryLevel
        if level >= 0 {
            batteryPct = Int(level * 100)
        }
        switch UIDevice.current.batteryState {
        case .charging: batteryState = "Charging"
        case .full: batteryState = "Full"
        case .unplugged: batteryState = "Discharging"
        default: batteryState = "Unknown"
        }
        #endif

        return IOSTelemetrySnapshot(
            totalMemoryBytes: totalMem,
            appMemoryFootprintBytes: appFootprint,
            freeStorageBytes: storage.free,
            totalStorageBytes: storage.total,
            thermalStateLabel: thermalLabel,
            batteryPercent: batteryPct,
            batteryStateLabel: batteryState,
            networkInterface: networkInterface
        )
    }

    private static func currentTaskMemoryBytes() -> UInt64 {
        var info = mach_task_basic_info()
        var count = mach_msg_type_number_t(MemoryLayout<mach_task_basic_info>.size / MemoryLayout<integer_t>.size)
        let kerr: kern_return_t = withUnsafeMutablePointer(to: &info) {
            $0.withMemoryRebound(to: integer_t.self, capacity: Int(count)) {
                task_info(mach_task_self_, task_flavor_t(MACH_TASK_BASIC_INFO), $0, &count)
            }
        }
        return kerr == KERN_SUCCESS ? info.resident_size : 0
    }

    private static func readStorageCapacity() -> (free: Int64, total: Int64) {
        let homeUrl = URL(fileURLWithPath: NSHomeDirectory())
        let values = try? homeUrl.resourceValues(forKeys: [.volumeAvailableCapacityForImportantUsageKey, .volumeTotalCapacityKey])
        let free = values?.volumeAvailableCapacityForImportantUsage ?? 0
        let total = Int64(values?.volumeTotalCapacity ?? 0)
        return (free, total)
    }
}
