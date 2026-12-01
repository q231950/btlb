//
//  CreateAccountView.swift
//
//
//  Created by Martin Kim Dung-Pham on 03.12.23.
//

import Combine
import  CoreData
import Foundation
import SwiftUI

import LibraryCore
import Persistence

enum SignInState: Equatable, Sendable {
    static func == (lhs: SignInState, rhs: SignInState) -> Bool {
        if case .signedIn = lhs, case .signedOut = rhs {
            false
        } else if case .signedOut = lhs, case .signedIn = rhs {
            false
        } else {
            true
        }
    }

    case signedOut
    case signedIn(any LibraryCore.Account)
}

@MainActor
class CreateAccountViewModel: ObservableObject {
    @Published var account: (any Account)?
    @Published var activationState: SignInState

    lazy var signInViewModel: SignInViewModel = SignInViewModel(publisher: signInPublisher)
    private var cancellables: Set<AnyCancellable>

    init(account: (any Account)? = nil, activationState: SignInState = .signedOut, cancellables: Set<AnyCancellable> = Set<AnyCancellable>()) {
        self.account = account
        self.activationState = activationState
        self.cancellables = cancellables
    }

    var signInPublisher: CurrentValueSubject<SignInState, Never> {
        let publisher = CurrentValueSubject<SignInState, Never>(.signedOut)

        publisher.sink { activationState in
            Task {
                if case let .signedIn(account) = activationState {
                    self.account = account
                }

                self.activationState = activationState
            }
        }.store(in: &cancellables)

        return publisher
    }
}

public struct CreateAccountView: View {

    /// Owned by the view, so the sign-in keeps its progress when the view that presents it updates,
    /// for example when the new account appears in the list behind the sheet.
    @StateObject private var viewModel: CreateAccountViewModel
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    public init() {
        self.init(viewModel: CreateAccountViewModel())
    }

    init(viewModel: @autoclosure @escaping () -> CreateAccountViewModel) {
        _viewModel = StateObject(wrappedValue: viewModel())
    }

    public var body: some View {
        NavigationStack {
            switch viewModel.activationState {
            case .signedOut:
                SignInView(viewModel: viewModel.signInViewModel)
            case .signedIn(let account):
                if let managedAccount = account as? NSManagedObject {
                    SignInSuccessView(viewModel: SignInSuccessViewModel(account: account, identifier: managedAccount.objectID)) {
                        dismiss()
                    }
                }
            }
        }
        // No bounce with Reduce Motion, the screens change without animation.
        .animation(reduceMotion ? nil : .bouncy, value: viewModel.activationState)
    }
}

#if DEBUG
#Preview {
    CreateAccountView(viewModel: CreateAccountViewModel(activationState: .signedOut))
}
#endif
