//
//  AvatarView.swift
//  Accounts
//
//  Created by Martin Kim Dung-Pham on 13.02.25.
//

import Foundation
import SwiftUI

import AccessibilityIdentifiers

public enum AvatarSize {
    case small
    case standard
    case large

    var width: CGFloat {
        switch self {
        case .small: 50
        case .standard: 120
        case .large: 250
        }
    }

    var lineWidth: CGFloat {
        switch self {
        case .small: 2
        case .standard: 4
        case .large: 10
        }
    }
}

public struct AvatarView: View {
    let editAction: (() -> Void)?
    var avatar: Avatar
    private let selected: Bool
    private let size: AvatarSize

    public init(_ avatarName: String?, size: AvatarSize = .standard, selected: Bool = false, editAction: (() -> Void)? = nil) {
        self.avatar = Avatar(imageName: avatarName)
        self.selected = selected
        self.size = size
        self.editAction = editAction
    }

    init(_ avatar: Avatar?, size: AvatarSize = .standard, selected: Bool = false, editAction: (() -> Void)? = nil) {
        self.avatar = avatar ?? Avatar(imageName: nil)
        self.selected = selected
        self.size = size
        self.editAction = editAction
    }

    public var body: some View {
        if let editAction {
            // One button for the whole avatar, the pencil only shows that it can be changed.
            Button {
                editAction()
            } label: {
                image
            }
            .accessibilityLabel(Text("change avatar accessibility label", bundle: .module))
            // A short name to say with Voice Control, the label works too.
            .accessibilityInputLabels([Text("change avatar button input label", bundle: .module), Text("change avatar accessibility label", bundle: .module)])
            .accessibilityIdentifier(AccessibilityIdentifier.AccountEdit.changeAvatar)
        } else {
            image
        }
    }

    /// The image is decorative: the asset name ("avatar-tiger") means nothing to VoiceOver users.
    /// Where an avatar is chosen, the button around it carries the avatar's name.
    @ViewBuilder private var image: some View {
        Image(decorative: avatar.imageName, bundle: .module)
            .resizable()
            .frame(width: size.width, height: size.width)
            .clipShape(Circle())
            .if(editAction != nil) { v in
                v.overlay {
                    Image(systemName: "square.and.pencil")
                        .offset(CGSizeMake(0, -2))
                        .foregroundStyle(.primary)
                        .padding(5)
                        .background(.thinMaterial, in: .circle)
                        .frame(width: 40, height: 40)
                        .offset(CGSize(width: size.width * 0.375, height: size.width * 0.375))
                        .accessibilityHidden(true)
                }
            }
            .if(selected) { v in
                    v.background {
                        Circle()
                            .stroke(.primary.opacity(0.8), lineWidth: size.lineWidth)
                    }
                    .background {
                        Circle()
                            .stroke(.ultraThickMaterial, lineWidth: size.lineWidth*2)
                    }
            }
    }
}

extension View {
    @ViewBuilder func `if`<Content: View>(_ condition: Bool, transform: (Self) -> Content) -> some View {
        if condition {
            transform(self)
        } else {
            self
        }
    }
}

#Preview {
    ScrollView {
        AvatarView("avatar-cat", size: .large) {}

        AvatarView("avatar-cat", size: .large, selected: true)

        AvatarView("avatar-cat", selected: true)

        AvatarView("avatar-cat") {}

        AvatarView(.init(imageName: "avatar-horse"))

        AvatarView("avatar-cat", size: .small)
    }
}
