struct ArrivalProgress {
    private(set) var next = 0
    private(set) var pending = false

    mutating func arrive(distance: Double, radius: Double, accuracy: Double, age: Double, count: Int,
                         sheetBusy: Bool = false) -> Bool {
        guard next < count, !pending, !sheetBusy, (0...40).contains(accuracy),
              (0...15).contains(age), distance >= 0, distance <= min(40, radius) else { return false }
        pending = true
        return true
    }

    mutating func dismiss() {
        guard pending else { return }
        next += 1
        pending = false
    }
}
