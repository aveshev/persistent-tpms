import Foundation

/// The sensors the app decodes. The raw value is what the database stores, the same as Android's
/// `SensorBrand.code`: it never changes, a new brand takes the next one.
public enum SensorBrand: Int, CaseIterable, Sendable {
    case pecham = 1, bekubeeKy = 2, wicarlink = 3, bekubeeTpms = 4, sysgration = 5, tcTpms = 6, sy4300 = 7, yc0001 = 8

    public var name: String {
        switch self {
        case .pecham: "Pecham"
        case .bekubeeKy: "Bekubee KY"
        case .wicarlink: "Wicarlink"
        case .bekubeeTpms: "Bekubee TPMS"
        case .sysgration: "Sysgration"
        case .tcTpms: "TC.TPMS"
        case .sy4300: "SY-4300"
        // Decoded from the vendor app's code, no YC-0001 was ever captured, see RawSy4300.kt
        case .yc0001: "YC-0001 (experimental)"
        }
    }

    /// Sysgration reports its battery as a percentage, the others as a voltage
    public var reportsPercent: Bool { self == .sysgration }

    /// Pecham's, Bekubee KY's, SY-4300's and YC-0001's advertisements carry no ID: Android identifies them by their
    /// Bluetooth address, which iOS doesn't give. iOS gives each phone its own identifier for them
    /// instead, so they're bound again on each iPhone.
    public var isIdentifiedByAddress: Bool { [.pecham, .bekubeeKy, .sy4300, .yc0001].contains(self) }

    /// With which of its kinds sent [variant], named like on the sensor models page, or the brand
    /// alone when it's unknown: a sensor not heard yet. Like the Android app's SensorBrand.label.
    public func name(variant: SensorVariant?) -> String {
        switch variant {
        case .v1: "\(name) v1"
        case .v2: "\(name) v2"
        case nil: name
        }
    }

    /// What's known of this brand's sensors, of the kind [variant] when it makes several, as measured
    /// with the app: the same as the sensor models page (docs/sensors.md), change both together. nil
    /// for the models not measured yet, and for a Wicarlink sensor of an unknown kind. Like the
    /// Android app's SensorModelInfoDialog.
    public func modelDescription(variant: SensorVariant?) -> SensorModelDescription? {
        switch (self, variant) {
        case (.wicarlink, .v1): SensorModelDescription(
            updates: "Every 5.5 minutes, whether the vehicle moves or not, and at once whenever the pressure changes significantly.",
            steps: "0.1 bar (about 1.5 psi). A tyre between two steps can read one step lower when cold, and the next one up once warm.",
            rotation: "Not detected."
        )
        case (.wicarlink, .v2): SensorModelDescription(
            updates: "Every 10 minutes while the vehicle stands still. As soon as the wheel starts turning it sends an update at once, then about every 2 minutes: for at least 8 minutes, and for as long as the ride goes on. Back to every 10 minutes a while after it stops. Also at once when inflated, when taken off the valve, and when the pressure falls by about 2.7 psi (0.19 bar).",
            steps: "About 0.45 psi (3.1 kPa). A steady tyre can go back and forth by one step as its temperature changes.",
            rotation: "Detected when the wheel starts turning."
        )
        case (.pecham, _): SensorModelDescription(
            updates: "Every minute while the wheel rotates. While stationary, only when the pressure is below about 22 psi. In either case, whenever the pressure changes significantly.",
            steps: "About 0.45 psi (3.1 kPa), shown rounded to 0.1 psi: a steady tyre can go back and forth by one step.",
            rotation: "Detected."
        )
        case (.tcTpms, _): SensorModelDescription(
            updates: "Every 5 minutes, whether the vehicle moves or not, and at once when the pressure changes by about 1.5 psi.",
            steps: "0.1 psi.",
            rotation: "Not detected."
        )
        case (.sy4300, _): SensorModelDescription(
            updates: "About every 3 minutes, whether the vehicle moves or not: each sensor keeps its own steady interval, between 2.9 and 3 minutes. During a fast leak, at every 0.1 psi drop instead.",
            steps: "0.1 psi. A steady tyre follows its temperature one step at a time.",
            rotation: "Not detected."
        )
        case (.wicarlink, nil), (.bekubeeKy, _), (.bekubeeTpms, _), (.sysgration, _), (.yc0001, _): nil
        }
    }
}

/// How a sensor model updates, see SensorBrand.modelDescription
public struct SensorModelDescription: Sendable {
    public let updates: String
    public let steps: String
    public let rotation: String
}

/// Which of a brand's kinds of sensors sent a packet, for the brands which make several that behave
/// differently: only Wicarlink so far, see AdvertisingPacket.variant. Read from each packet rather
/// than stored with the sensor, like the Android app's SensorVariant.
public enum SensorVariant: Sendable {
    /// Wicarlink's older sensors: in steps of 0.1 bar, every 5.5 minutes
    case v1
    /// Wicarlink's newer sensors: in steps of 3.1 kPa, every 10 minutes, every 2 riding
    case v2
}

/// Where a Sysgration sensor says it is, from its own standpoint
public enum SensorLocation: UInt8, CaseIterable, Sendable {
    case frontLeft = 0x80, frontRight = 0x81, rearLeft = 0x82, rearRight = 0x83

    /// Android's ordinal, which the database's location column is built from
    var ordinal: Int { Int(rawValue - 0x80) }

    public var axle: Axle { self == .frontLeft || self == .frontRight ? .front : .rear }
    public var side: Side { self == .frontLeft || self == .rearLeft ? .left : .right }

    public enum Axle: Int, Sendable { case front = 0, rear = 1 }
    public enum Side: Int, Sendable { case left = 0, right = 1 }
}

/// A decoded advertisement: what Android's `Tyre.SensorInput` is
public struct SensorReading: Hashable, Sendable {
    public var timestamp: Double
    public var rssi: Int
    public var sensorId: Int
    public var pressure: Pressure
    public var temperature: Temperature
    public var brand: SensorBrand
    /// An alarm raised by the sensor itself, only Sysgration and Wicarlink send one
    public var isAlarm: Bool
    public var batteryVoltage: Voltage?
    public var batteryPercent: Int?
    /// Where a Sysgration sensor says it is
    public var location: SensorLocation?
    /// The whole advertisement, as Android's database stores it
    public var raw: Data

    public init(
        timestamp: Double, rssi: Int, sensorId: Int, pressure: Pressure, temperature: Temperature, brand: SensorBrand,
        isAlarm: Bool, batteryVoltage: Voltage?, batteryPercent: Int?, location: SensorLocation?, raw: Data
    ) {
        self.timestamp = timestamp
        self.rssi = rssi
        self.sensorId = sensorId
        self.pressure = pressure
        self.temperature = temperature
        self.brand = brand
        self.isAlarm = isAlarm
        self.batteryVoltage = batteryVoltage
        self.batteryPercent = batteryPercent
        self.location = location
        self.raw = raw
    }
}

extension SensorReading {
    /// Which of its brand's kinds of sensors sent it, read from [raw], see SensorVariant
    public var variant: SensorVariant? { AdvertisingPacket(bytes: raw).variant }

    /// The brand of the sensor which sent it, with its kind, see SensorBrand.name(variant:)
    public var brandName: String { brand.name(variant: variant) }
}
