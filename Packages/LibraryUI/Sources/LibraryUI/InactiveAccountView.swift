//
//  InactiveAccountView.swift
//  
//
//  Created by Martin Kim Dung-Pham on 25.11.22.
//

import Foundation
import SwiftUI

import AccessibilityIdentifiers
import LibraryCore

public struct InactiveAccountView: View {

    @State private var isActivating = ActivationState.inactive
    @Environment(\.accountActivating) private var accountActivating: AccountActivating

    let account: Account

    public init(account: Account) {
        self.account = account
    }

    public var body: some View {
        switch isActivating {
        case .activating:
            Text("activating copy".localized)
        case .activated:
            EmptyView()
        case .inactive:
            activationRow(text: "not activated copy", actionTitle: "activate account button title")
        case .error:
            activationRow(text: "activation failed copy", actionTitle: "activate account retry button title")
        case .signInFailed:
            Text(ActivationAnnouncement.signInFailed.message)
        }
    }

    @ViewBuilder private func activationRow(text: String, actionTitle: String) -> some View {
        // Stacked at accessibility text sizes, where the text and the button side by side squeeze each other.
        AdaptiveStack {
            Text(text.localized)

            Spacer()

            Button {
                isActivating = .activating
                Task { @MainActor in
                    isActivating = await accountActivating.activate(account)

                    // The row changes its text or disappears while focus is elsewhere, so the result is announced.
                    if let announcement = ActivationAnnouncement(state: isActivating) {
                        Announcer.announce(announcement.message, priority: announcement.priority)
                    }
                }
            } label: {
                Text(actionTitle.localized)
            }
            .buttonStyle(.bordered)
            .accessibilityIdentifier(AccessibilityIdentifier.Accounts.inactiveActivate)
        }
    }
}
