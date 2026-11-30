//
//  DescriptiveToggle.swift
//  
//
//  Created by Martin Kim Dung-Pham on 09.05.23.
//

import SwiftUI

public struct DescriptiveToggle: View, Identifiable {

    public var id = UUID()

    private let title: LocalizedStringKey
    private let description: LocalizedStringKey
    private let disabledReason: LocalizedStringKey?
    private let bundle: Bundle?
    private var isOn: Binding<Bool>

    @Environment(\.isEnabled) private var isEnabled

    /// - Parameters:
    ///   - disabledReason: why the toggle can't be changed while it is disabled, for example "Notifications are turned off for BTLB in the Settings app."
    ///     VoiceOver reads it before the description.
    public init(title: LocalizedStringKey, description: LocalizedStringKey, disabledReason: LocalizedStringKey? = nil, bundle: Bundle?, isOn: Binding<Bool>) {
        self.title = title
        self.description = description
        self.disabledReason = disabledReason
        self.bundle = bundle
        self.isOn = isOn
    }

    public var body: some View {
        VStack {
            Toggle(isOn: isOn) {
                Text(title, bundle: bundle)
            }
            .bold()
            .padding(.bottom, 5)
            // The description is read with the toggle, so it isn't lost when navigating by controls
            .accessibilityHint(accessibilityHint)

            Text(description, bundle: bundle)
                .frame(maxWidth: .infinity, alignment: .leading)
                .font(.body)
                .accessibilityHidden(true)
        }
    }

    private var accessibilityHint: Text {
        if !isEnabled, let disabledReason {
            Text(disabledReason, bundle: bundle) + Text(verbatim: " ") + Text(description, bundle: bundle)
        } else {
            Text(description, bundle: bundle)
        }
    }
}

#if DEBUG
struct DescriptiveToggle_Previews: PreviewProvider {

    static var previews: some View {
        VStack {
            DescriptiveToggle(title: "Dystopia", description: "Turning this on will end the world.", bundle: nil, isOn: .constant(false))

            DescriptiveToggle(title: "Utopia", description: "Turning this on will put an end to climate change.", bundle: nil, isOn: .constant(true))

            DescriptiveToggle(title: "Utopia", description: "Turning this on will put an end to climate change. Turning this on will put an ge. Turning this on will put an end to climate change.", bundle: nil, isOn: .constant(true))
        }
    }
}
#endif
